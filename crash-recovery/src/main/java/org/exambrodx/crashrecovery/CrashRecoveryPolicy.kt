package org.exambrodx.crashrecovery

import android.app.ApplicationExitInfo

internal object CrashRecoveryPolicy {
    internal data class ExitRecord(
        val processName: String,
        val reason: Int,
        val timestamp: Long
    )

    /** Two newest unhandled main-process exits must both be Java/native crashes. */
    fun newestConsecutiveCrash(
        records: List<ExitRecord>,
        processName: String,
        baselineTimestamp: Long,
        lastNotifiedTimestamp: Long
    ): Long? {
        val latestUnhandled = records.asSequence()
            .filter {
                it.processName == processName &&
                    it.timestamp > baselineTimestamp &&
                    it.timestamp > lastNotifiedTimestamp
            }
            .sortedByDescending { it.timestamp }
            .take(2)
            .toList()

        if (latestUnhandled.size != 2) return null
        if (!isCrash(latestUnhandled[0].reason) || !isCrash(latestUnhandled[1].reason)) return null
        return latestUnhandled[0].timestamp
    }

    private fun isCrash(reason: Int): Boolean =
        reason == ApplicationExitInfo.REASON_CRASH ||
            reason == ApplicationExitInfo.REASON_CRASH_NATIVE
}
