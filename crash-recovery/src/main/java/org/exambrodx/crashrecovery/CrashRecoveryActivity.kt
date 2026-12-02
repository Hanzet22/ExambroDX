package org.exambrodx.crashrecovery

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log

/** Dedicated recovery dialog host, separate from MainActivity. */
class CrashRecoveryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashTimestamp = intent.getLongExtra(CrashRecoveryManager.EXTRA_CRASH_TIMESTAMP, -1L)
        val targetActivity = intent.getStringExtra(CrashRecoveryManager.EXTRA_TARGET_ACTIVITY)
            ?: CrashRecoveryContract.resolveMainActivity(this)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Unexpectedly Crash Happened")
            .setMessage(
                "ExambroDX detected two consecutive application crashes. " +
                    "You can review the diagnostic logs after continuing."
            )
            .setPositiveButton("Continue", null)
            .create()

        dialog.setOnDismissListener {
            if (!targetActivity.isNullOrBlank()) {
                startActivity(
                    Intent().setClassName(packageName, targetActivity)
                        .putExtra("org.exambrodx.OPEN_DIAGNOSTIC_LOGS", true)
                )
            } else {
                Log.e(TAG, "Cannot continue: main Activity metadata is missing")
            }
            finish()
        }
        dialog.show()

        // Record only after the dedicated recovery UI has been displayed.
        if (crashTimestamp >= 0L) {
            getSharedPreferences(CrashRecoveryManager.PREFERENCES_NAME, MODE_PRIVATE)
                .edit()
                .putLong(CrashRecoveryManager.LAST_NOTIFIED_KEY, crashTimestamp)
                .apply()
        }
    }

    private companion object {
        const val TAG = "ExambroDX.CrashRecovery"
    }
}
