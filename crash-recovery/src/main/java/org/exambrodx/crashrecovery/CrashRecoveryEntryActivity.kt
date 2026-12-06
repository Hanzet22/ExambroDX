package org.exambrodx.crashrecovery

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log

/** Launcher router that checks crash history before the main Activity is created. */
class CrashRecoveryEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashRecoveryManager.installApi29FallbackHandler(this)

        val targetActivity = CrashRecoveryContract.resolveMainActivity(this)
        if (targetActivity.isNullOrBlank()) {
            Log.e(TAG, "Missing application metadata: " + CrashRecoveryContract.MAIN_ACTIVITY_META_DATA)
            finish()
            return
        }

        val crashTimestamp = CrashRecoveryManager.findUnnotifiedCrashSequence(this)
        if (crashTimestamp == null) {
            launchMainActivity(targetActivity)
        } else {
            startActivity(
                Intent(this, CrashRecoveryActivity::class.java)
                    .putExtra(CrashRecoveryManager.EXTRA_CRASH_TIMESTAMP, crashTimestamp)
                    .putExtra(CrashRecoveryManager.EXTRA_TARGET_ACTIVITY, targetActivity)
            )
            finish()
        }
    }

    private fun launchMainActivity(className: String) {
        startActivity(Intent().setClassName(packageName, className))
        finish()
    }

    private companion object {
        const val TAG = "ExambroDX.CrashRecovery"
    }
}

internal object CrashRecoveryContract {
    const val MAIN_ACTIVITY_META_DATA = "org.exambrodx.crashrecovery.MAIN_ACTIVITY"

    @Suppress("DEPRECATION")
    fun resolveMainActivity(activity: Activity): String? {
        val appInfo = activity.packageManager.getApplicationInfo(
            activity.packageName,
            PackageManager.GET_META_DATA
        )
        return appInfo.metaData?.getString(MAIN_ACTIVITY_META_DATA)
    }
}
