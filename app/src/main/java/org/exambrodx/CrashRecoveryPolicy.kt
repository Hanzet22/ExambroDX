package org.exambrodx

import android.app.ApplicationExitInfo

/**
 * Pure policy for deciding whether the latest two exits were consecutive crashes
 * of the current application process.
 */
internal object CrashRecoveryPolicy {
    internal data class ExitRecord(
        val processName: String,
        val reason: Int,
        val timestamp: Long
    )

    /**
     * Returns the timestamp of the newest crash when two consecutive crash records
     * are present after the feature baseline and the newest event has not been shown.
     *
     * Android returns process-exit history newest first, but this method sorts by
     * timestamp so its behavior does not depend on the input order.
     */
    fun crashTimestampToNotify(
        records: List<ExitRecord>,
        currentProcessName: String,
        baselineTimestamp: Long,
        lastNotifiedTimestamp: Long
    ): Long? {
        val currentProcessExits = records
            .asSequence()
            .filter { it.processName == currentProcessName }
            .filter { it.timestamp > baselineTimestamp }
            .sortedByDescending { it.timestamp }
            .take(2)
            .toList()

        if (currentProcessExits.size < 2) return null

        val newest = currentProcessExits[0]
        val previous = currentProcessExits[1]
        if (!isCrashReason(newest.reason) || !isCrashReason(previous.reason)) return null
        if (newest.timestamp <= lastNotifiedTimestamp) return null

        return newest.timestamp
    }

    fun isCrashReason(reason: Int): Boolean =
        reason == ApplicationExitInfo.REASON_CRASH ||
            reason == ApplicationExitInfo.REASON_CRASH_NATIVE
}
