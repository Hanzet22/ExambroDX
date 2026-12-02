package org.exambrodx.crashrecovery

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle

/** Dedicated UI component for crash recovery; it is not hosted by MainActivity. */
class CrashRecoveryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashTimestamp = intent.getLongExtra(
            CrashRecoveryManager.EXTRA_CRASH_TIMESTAMP,
            -1L
        )
        val dialog = AlertDialog.Builder(this)
            .setTitle("ExambroDX has stopped unexpectedly")
            .setMessage(
                "ExambroDX detected two consecutive application crashes. " +
                    "You can review the diagnostic logs after dismissing this notice."
            )
            .setPositiveButton("Continue") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .create()

        dialog.setOnDismissListener { finish() }
        dialog.show()

        if (crashTimestamp >= 0L) {
            getSharedPreferences("crash_recovery_state", MODE_PRIVATE)
                .edit()
                .putLong("last_notified_timestamp", crashTimestamp)
                .apply()
        }
    }
}
