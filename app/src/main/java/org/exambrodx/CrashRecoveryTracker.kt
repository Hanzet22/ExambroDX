package org.exambrodx

import android.app.ActivityManager
import android.app.Application
import android.content.Context

/**
 * Reads Android's process-exit history and decides whether to show an in-app
 * recovery dialog on the next foreground launch.
 *
 * This cannot show a dialog in the process that has already crashed.
 */
internal object CrashRecoveryTracker {
    private const val PREFERENCES = "exambrodx_crash_recovery"
    private const val BASELINE_TIMESTAMP = "baseline_timestamp"
    private const val LAST_NOTIFIED_TIMESTAMP = "last_notified_crash_timestamp"
    private const val HISTORY_LIMIT = 32

    fun initializeBaselineIfNeeded(context: Context) {
        val app = context.applicationContext
        val preferences = app.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.contains(BASELINE_TIMESTAMP)) return

        preferences.edit()
            .putLong(BASELINE_TIMESTAMP, System.currentTimeMillis())
            .apply()
        DiagnosticLogStore.info(
            app,
            "CrashRecovery",
            "Crash recovery baseline initialized"
        )
    }

    fun consumeAndShouldShow(context: Context): Boolean {
        val app = context.applicationContext
        val preferences = app.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val baseline = preferences.getLong(BASELINE_TIMESTAMP, -1L)
        if (baseline < 0L) {
            // Fail closed if initialization could not complete during onCreate().
            initializeBaselineIfNeeded(app)
            return false
        }

        val activityManager = app.getSystemService(ActivityManager::class.java)
            ?: return false
        val processName = Application.getProcessName()
        val exits = runCatching {
            activityManager.getHistoricalProcessExitReasons(
                app.packageName,
                0,
                HISTORY_LIMIT
            )
        }.getOrElse { error ->
            DiagnosticLogStore.warn(
                app,
                "CrashRecovery",
                "Unable to read Android process-exit history: ${error.javaClass.simpleName}"
            )
            return false
        }

        val lastNotified = preferences.getLong(LAST_NOTIFIED_TIMESTAMP, -1L)
        val records = exits.map { exit ->
            CrashRecoveryPolicy.ExitRecord(
                processName = exit.processName,
                reason = exit.reason,
                timestamp = exit.timestamp
            )
        }
        val crashTimestamp = CrashRecoveryPolicy.crashTimestampToNotify(
            records = records,
            currentProcessName = processName,
            baselineTimestamp = baseline,
            lastNotifiedTimestamp = lastNotified
        ) ?: return false

        // apply() updates the in-memory preference immediately, preventing duplicate
        // dialogs during Activity recreation while persisting asynchronously.
        preferences.edit()
            .putLong(LAST_NOTIFIED_TIMESTAMP, crashTimestamp)
            .apply()
        return true
    }
}
