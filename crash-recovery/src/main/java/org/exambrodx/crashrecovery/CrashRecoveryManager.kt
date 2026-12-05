package org.exambrodx.crashrecovery

import android.annotation.TargetApi
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.util.Log

/** Reads Android process-exit history before the main Activity starts. */
internal object CrashRecoveryManager {
    private const val TAG = "ExambroDX.CrashRecovery"
    private const val PREFERENCES = "crash_recovery_state"
    private const val BASELINE_TIMESTAMP = "baseline_timestamp"
    private const val LAST_NOTIFIED_TIMESTAMP = "last_notified_timestamp"
    private const val FALLBACK_CRASH_TIMESTAMPS = "api29_uncaught_crash_timestamps"
    private const val HISTORY_LIMIT = 32
    private const val FALLBACK_HISTORY_LIMIT = 8
    private const val FALLBACK_WINDOW_MS = 24L * 60L * 60L * 1000L

    /**
     * Android 10 has no ApplicationExitInfo API. Install a chained uncaught-exception
     * handler so API 29 can persist Java/Kotlin crash timestamps before the process exits.
     * Native crashes and OS process kills remain outside this fallback's coverage.
     */
    fun installApi29FallbackHandler(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return
        val current = Thread.getDefaultUncaughtExceptionHandler()
        if (current is Api29CrashExceptionHandler) return
        Thread.setDefaultUncaughtExceptionHandler(
            Api29CrashExceptionHandler(context.applicationContext, current)
        )
    }

    fun findUnnotifiedCrashSequence(context: Context): Long? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            findPlatformCrashSequence(context)
        } else {
            findApi29FallbackCrashSequence(context)
        }
    }

    private fun findApi29FallbackCrashSequence(context: Context): Long? {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!preferences.contains(BASELINE_TIMESTAMP)) {
            preferences.edit().putLong(BASELINE_TIMESTAMP, now).commit()
        }
        val baseline = preferences.getLong(BASELINE_TIMESTAMP, -1L)
        val lastNotified = preferences.getLong(LAST_NOTIFIED_TIMESTAMP, -1L)
        val timestamps = preferences.getStringSet(FALLBACK_CRASH_TIMESTAMPS, emptySet())
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
        val candidate = CrashRecoveryPolicy.newestFallbackCrash(
            timestamps = timestamps,
            baselineTimestamp = baseline,
            lastNotifiedTimestamp = lastNotified,
            nowTimestamp = now,
            maxAgeMs = FALLBACK_WINDOW_MS
        )
        Log.i(TAG, "API 29 fallback check: crashMarkers=" + timestamps.size +
            ", baseline=" + baseline + ", lastNotified=" + lastNotified +
            ", candidateCrashTimestamp=" + candidate +
            ", recoveryRequired=" + (candidate != null))
        return candidate
    }

    @TargetApi(Build.VERSION_CODES.R)
    private fun findPlatformCrashSequence(context: Context): Long? {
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
        val now = System.currentTimeMillis()
        if (!preferences.contains(BASELINE_TIMESTAMP)) {
            preferences.edit().putLong(BASELINE_TIMESTAMP, now).apply()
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

    private fun persistApi29Crash(context: Context) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val timestamp = System.currentTimeMillis()
        val existing = preferences.getStringSet(FALLBACK_CRASH_TIMESTAMPS, emptySet()).orEmpty()
        val retained = (existing + timestamp.toString())
            .mapNotNull { it.toLongOrNull() }
            .sorted()
            .takeLast(FALLBACK_HISTORY_LIMIT)
            .map { it.toString() }
            .toSet()
        if (!preferences.edit().putStringSet(FALLBACK_CRASH_TIMESTAMPS, retained).commit()) {
            Log.e(TAG, "Unable to persist API 29 crash marker")
        }
    }

    private class Api29CrashExceptionHandler(
        private val context: Context,
        private val delegate: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            runCatching { persistApi29Crash(context) }
                .onFailure { Log.e(TAG, "Unable to record API 29 crash marker", it) }
            if (delegate != null) {
                delegate.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    internal const val EXTRA_CRASH_TIMESTAMP = "crash_timestamp"
    internal const val EXTRA_TARGET_ACTIVITY = "target_activity"
    internal const val PREFERENCES_NAME = PREFERENCES
    internal const val LAST_NOTIFIED_KEY = LAST_NOTIFIED_TIMESTAMP
}
