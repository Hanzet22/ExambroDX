package org.exambrodx.crashrecovery

import android.annotation.TargetApi
import android.app.ApplicationExitInfo
import android.os.Build

internal object CrashRecoveryPolicy {
    internal data class ExitRecord(
        val processName: String,
        val pid: Int,
        val reason: Int,
        val timestamp: Long
    )

    /**
     * Detect two consecutive main-process crashes.
     * API 36 emulator history exposed a crash and a later resource-kill record
     * for the same PID within seconds. Reconcile near-adjacent records for one
     * PID before evaluating exit order, retaining a crash reason when present.
     */
    @TargetApi(Build.VERSION_CODES.R)
    fun newestConsecutiveCrash(
        records: List<ExitRecord>,
        processName: String,
        baselineTimestamp: Long,
        lastNotifiedTimestamp: Long
    ): Long? {
        val eligible = records.asSequence()
            .filter {
                it.processName == processName && it.pid > 0 &&
                    it.timestamp > baselineTimestamp &&
                    it.timestamp > lastNotifiedTimestamp
            }
            .sortedBy { it.timestamp }
            .toList()

        val processExits = mutableListOf<ExitRecord>()
        for (record in eligible) {
            val previous = processExits.lastOrNull()
            if (
                previous != null &&
                previous.pid == record.pid &&
                record.timestamp - previous.timestamp <= SAME_PID_DUPLICATE_WINDOW_MS
            ) {
                val mergedReason = when {
                    isCrash(previous.reason) -> previous.reason
                    isCrash(record.reason) -> record.reason
                    else -> record.reason
                }
                processExits[processExits.lastIndex] = record.copy(reason = mergedReason)
            } else {
                processExits += record
            }
        }

        val latestUnhandled = processExits.asReversed().take(2)
        if (latestUnhandled.size != 2) return null
        if (!isCrash(latestUnhandled[0].reason) || !isCrash(latestUnhandled[1].reason)) return null
        return latestUnhandled[0].timestamp
    }

    /**
     * API 29 fallback: count two recent persisted uncaught Java/Kotlin crashes.
     * This is deliberately narrower than ApplicationExitInfo: it cannot detect
     * native crashes, ANRs, force-stops, or OS process kills.
     */
    fun newestFallbackCrash(
        timestamps: List<Long>,
        baselineTimestamp: Long,
        lastNotifiedTimestamp: Long,
        nowTimestamp: Long,
        maxAgeMs: Long
    ): Long? {
        if (maxAgeMs <= 0L) return null
        val eligible = timestamps.asSequence()
            .filter {
                it > baselineTimestamp &&
                    it > lastNotifiedTimestamp &&
                    it <= nowTimestamp &&
                    nowTimestamp - it <= maxAgeMs
            }
            .distinct()
            .sorted()
            .toList()
        if (eligible.size < 2) return null
        return eligible.last()
    }

    @TargetApi(Build.VERSION_CODES.R)
    private fun isCrash(reason: Int): Boolean =
        reason == ApplicationExitInfo.REASON_CRASH ||
            reason == ApplicationExitInfo.REASON_CRASH_NATIVE

    private const val SAME_PID_DUPLICATE_WINDOW_MS = 30_000L
}
