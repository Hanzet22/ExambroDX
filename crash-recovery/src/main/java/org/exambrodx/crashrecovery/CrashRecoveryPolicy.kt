package org.exambrodx.crashrecovery

import android.app.ApplicationExitInfo

internal object CrashRecoveryPolicy {
    internal data class ExitRecord(
        val processName: String,
        val reason: Int,
        val timestamp: Long
    )

    fun newestConsecutiveCrash(
        records: List<ExitRecord>,
        processName: String,
        baselineTimestamp: Long,
        lastNotifiedTimestamp: Long
    ): Long? {
        val latest = records.asSequence()
            .filter { it.processName == processName && it.timestamp > baselineTimestamp }
            .sortedByDescending { it.timestamp }
            .take(2)
            .toList()

        if (latest.size != 2) return null
        if (!isCrash(latest[0].reason) || !isCrash(latest[1].reason)) return null
        return latest[0].timestamp.takeIf { it > lastNotifiedTimestamp }
    }

    private fun isCrash(reason: Int): Boolean =
        reason == ApplicationExitInfo.REASON_CRASH ||
            reason == ApplicationExitInfo.REASON_CRASH_NATIVE
}
