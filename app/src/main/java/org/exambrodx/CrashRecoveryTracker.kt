package org.exambrodx

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context

/**
 * Detects repeated process crashes from Android's process-exit history.
 *
 * The custom recovery dialog is shown on the next app launch, because Android
 * has already terminated the process that crashed.
 */
internal object CrashRecoveryTracker {
    private const val PREFERENCES = "exambrodx_crash_recovery"
    private const val LAST_PROCESSED_TIMESTAMP = "last_processed_exit_timestamp"
    private const val CRASH_STREAK = "crash_streak"
    private const val CRASH_THRESHOLD = 2
    private const val HISTORY_LIMIT = 32

    fun consumeAndShouldShow(context: Context): Boolean {
        val app = context.applicationContext
        val manager = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false
        val preferences = app.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val lastProcessed = preferences.getLong(LAST_PROCESSED_TIMESTAMP, -1L)
        if (lastProcessed < 0L) {
            // Establish a baseline so pre-feature exit history is not mistaken for new crashes.
            preferences.edit()
                .putLong(LAST_PROCESSED_TIMESTAMP, System.currentTimeMillis())
                .putInt(CRASH_STREAK, 0)
                .apply()
            return false
        }
        var streak = preferences.getInt(CRASH_STREAK, 0)
        val exits = runCatching {
            manager.getHistoricalProcessExitReasons(app.packageName, 0, HISTORY_LIMIT)
        }.getOrNull() ?: return false

        val newExits = exits
            .filter { it.timestamp > lastProcessed }
            .sortedBy { it.timestamp }
        if (newExits.isEmpty()) return false

        var latestTimestamp = lastProcessed
        for (exit in newExits) {
            latestTimestamp = maxOf(latestTimestamp, exit.timestamp)
            streak = nextStreak(streak, exit.reason)
        }

        val shouldShow = streak >= CRASH_THRESHOLD
        preferences.edit()
            .putLong(LAST_PROCESSED_TIMESTAMP, latestTimestamp)
            .putInt(CRASH_STREAK, if (shouldShow) 0 else streak)
            .apply()
        return shouldShow
    }

    internal fun nextStreak(current: Int, exitReason: Int): Int =
        if (isCrashReason(exitReason)) current + 1 else 0

    internal fun isCrashReason(exitReason: Int): Boolean =
        exitReason == ApplicationExitInfo.REASON_CRASH ||
            exitReason == ApplicationExitInfo.REASON_CRASH_NATIVE
}
