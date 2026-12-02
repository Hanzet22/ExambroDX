package org.exambrodx.crashrecovery

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * App-level crash recovery integration. The detector is independent from MainActivity;
 * it observes foreground Activity lifecycle and launches a dedicated recovery Activity.
 */
class CrashRecoveryManager private constructor(
    private val application: Application
) : Application.ActivityLifecycleCallbacks {
    private val preferences = application.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private var launchInProgress = false

    init {
        if (!preferences.contains(BASELINE_TIMESTAMP)) {
            preferences.edit().putLong(BASELINE_TIMESTAMP, System.currentTimeMillis()).apply()
        }
        application.registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityResumed(activity: Activity) {
        if (activity is CrashRecoveryActivity || launchInProgress) return
        if (Application.getProcessName() != application.packageName) return

        val manager = application.getSystemService(ActivityManager::class.java) ?: return
        val exits = runCatching {
            manager.getHistoricalProcessExitReasons(application.packageName, 0, HISTORY_LIMIT)
        }.getOrNull() ?: return

        val records = exits.map {
            CrashRecoveryPolicy.ExitRecord(it.processName, it.reason, it.timestamp)
        }
        val crashTimestamp = CrashRecoveryPolicy.newestConsecutiveCrash(
            records = records,
            processName = application.packageName,
            baselineTimestamp = preferences.getLong(BASELINE_TIMESTAMP, -1L),
            lastNotifiedTimestamp = preferences.getLong(LAST_NOTIFIED_TIMESTAMP, -1L)
        ) ?: return

        launchInProgress = true
        val intent = Intent(application, CrashRecoveryActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_CRASH_TIMESTAMP, crashTimestamp)
        runCatching { application.startActivity(intent) }
            .onFailure { launchInProgress = false }
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) {
        if (activity is CrashRecoveryActivity) launchInProgress = false
    }

    companion object {
        private const val PREFERENCES = "crash_recovery_state"
        private const val BASELINE_TIMESTAMP = "baseline_timestamp"
        internal const val LAST_NOTIFIED_TIMESTAMP = "last_notified_timestamp"
        internal const val EXTRA_CRASH_TIMESTAMP = "crash_timestamp"
        private const val HISTORY_LIMIT = 32

        @Volatile private var instance: CrashRecoveryManager? = null

        @JvmStatic
        fun install(application: Application) {
            if (instance == null) {
                synchronized(this) {
                    if (instance == null) instance = CrashRecoveryManager(application)
                }
            }
        }
    }
}
