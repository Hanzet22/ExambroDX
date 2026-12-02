package org.exambrodx.crashrecovery

import android.app.ApplicationExitInfo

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
            val sameRecentProcess = previous != null &&
                previous.pid == record.pid &&
                record.timestamp - previous.timestamp <= SAME_PID_DUPLICATE_WINDOW_MS

            if (!sameRecentProcess) {
                processExits += record
            } else {
                val previousIsCrash = isCrash(previous!!.reason)
                val currentIsCrash = isCrash(record.reason)
                processExits[processExits.lastIndex] = record.copy(
                    reason = when {
                        previousIsCrash -> previous.reason
                        currentIsCrash -> record.reason
                        else -> record.reason
                    }
                )
            }
        }

        val latestUnhandled = processExits.asReversed().take(2)
        if (latestUnhandled.size != 2) return null
        if (!isCrash(latestUnhandled[0].reason) || !isCrash(latestUnhandled[1].reason)) return null
        return latestUnhandled[0].timestamp
    }

    private fun isCrash(reason: Int): Boolean =
        reason == ApplicationExitInfo.REASON_CRASH ||
            reason == ApplicationExitInfo.REASON_CRASH_NATIVE

    private const val SAME_PID_DUPLICATE_WINDOW_MS = 30_000L
}
