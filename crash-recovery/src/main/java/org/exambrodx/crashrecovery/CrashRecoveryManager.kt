package org.exambrodx.crashrecovery

import android.app.ActivityManager
import android.content.Context
import android.util.Log

/** Reads Android process-exit history before the main Activity starts. */
internal object CrashRecoveryManager {
    private const val TAG = "ExambroDX.CrashRecovery"
    private const val PREFERENCES = "crash_recovery_state"
    private const val BASELINE_TIMESTAMP = "baseline_timestamp"
    private const val LAST_NOTIFIED_TIMESTAMP = "last_notified_timestamp"
    private const val HISTORY_LIMIT = 32

    fun findUnnotifiedCrashSequence(context: Context): Long? {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        if (activityManager == null) {
            Log.e(TAG, "ActivityManager unavailable; recovery check skipped")
            return null
        }

        val exits = try {
            activityManager.getHistoricalProcessExitReasons(context.packageName, 0, HISTORY_LIMIT)
        } catch (error: RuntimeException) {
            Log.e(TAG, "Unable to read historical process exit reasons", error)
            return null
        }

        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (!preferences.contains(BASELINE_TIMESTAMP)) {
            preferences.edit().putLong(BASELINE_TIMESTAMP, System.currentTimeMillis()).apply()
        }
        val baseline = preferences.getLong(BASELINE_TIMESTAMP, -1L)
        val lastNotified = preferences.getLong(LAST_NOTIFIED_TIMESTAMP, -1L)
        val records = exits.map { exit ->
            CrashRecoveryPolicy.ExitRecord(
                processName = exit.processName,
                pid = exit.pid,
                reason = exit.reason,
                timestamp = exit.timestamp
            )
        }
        val crashTimestamp = CrashRecoveryPolicy.newestConsecutiveCrash(
            records = records,
            processName = context.packageName,
            baselineTimestamp = baseline,
            lastNotifiedTimestamp = lastNotified
        )
        Log.i(TAG, "Recovery check: history=" + records.size +
            ", baseline=" + baseline + ", lastNotified=" + lastNotified +
            ", candidateCrashTimestamp=" + crashTimestamp +
            ", recoveryRequired=" + (crashTimestamp != null))
        return crashTimestamp
    }

    internal const val EXTRA_CRASH_TIMESTAMP = "crash_timestamp"
    internal const val EXTRA_TARGET_ACTIVITY = "target_activity"
    internal const val PREFERENCES_NAME = PREFERENCES
    internal const val LAST_NOTIFIED_KEY = LAST_NOTIFIED_TIMESTAMP
}
