package org.exambrodx.crashrecovery

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Dedicated recovery dialog host, separate from MainActivity. */
class CrashRecoveryActivity : Activity() {
    private var pendingCrashTimestamp: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingCrashTimestamp = intent.getLongExtra(CrashRecoveryManager.EXTRA_CRASH_TIMESTAMP, -1L)
        val targetActivity = intent.getStringExtra(CrashRecoveryManager.EXTRA_TARGET_ACTIVITY)
            ?: CrashRecoveryContract.resolveMainActivity(this)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Unexpectedly Crash Happened")
            .setMessage(
                "ExambroDX detected two consecutive application crashes. " +
                    "Review diagnostic logs before continuing, or continue to the browser."
            )
            .setNegativeButton("View logs", null)
            .setPositiveButton("Continue", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                showDiagnosticLogs()
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (continueToMainActivity(targetActivity)) dialog.dismiss()
            }
        }
        dialog.show()
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
    }

    private fun showDiagnosticLogs() {
        val file = File(applicationContext.filesDir, DIAGNOSTIC_LOG_FILE)
        val content = runCatching { if (file.isFile) file.readText() else "" }
            .getOrElse {
                Log.e(TAG, "Unable to read diagnostic log file", it)
                "Unable to read diagnostic logs: ${it.javaClass.simpleName}: ${it.message}"
            }.ifBlank {
                "No diagnostic entries have been saved yet. Android may not have provided a crash trace."
            }
        val output = TextView(this).apply {
            text = content.takeLast(MAX_DISPLAY_CHARS)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val scroll = ScrollView(this).apply {
            addView(output, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        AlertDialog.Builder(this)
            .setTitle("ExambroDX diagnostic logs")
            .setView(scroll)
            .setPositiveButton("Back", null)
            .setNeutralButton("Continue to browser") { _, _ ->
                val target = intent.getStringExtra(CrashRecoveryManager.EXTRA_TARGET_ACTIVITY)
                    ?: CrashRecoveryContract.resolveMainActivity(this)
                continueToMainActivity(target)
            }
            .show()
    }

    private fun continueToMainActivity(targetActivity: String?): Boolean {
        if (targetActivity.isNullOrBlank()) {
            appendRecoveryLog("Cannot continue: main Activity metadata is missing")
            Log.e(TAG, "Cannot continue: main Activity metadata is missing")
            showDiagnosticLogs()
            return false
        }
        return try {
            startActivity(
                Intent().setClassName(packageName, targetActivity)
                    .putExtra("org.exambrodx.OPEN_DIAGNOSTIC_LOGS", true)
            )
            if (pendingCrashTimestamp >= 0L) {
                getSharedPreferences(CrashRecoveryManager.PREFERENCES_NAME, MODE_PRIVATE)
                    .edit()
                    .putLong(CrashRecoveryManager.LAST_NOTIFIED_KEY, pendingCrashTimestamp)
                    .apply()
            }
            finish()
            true
        } catch (error: RuntimeException) {
            Log.e(TAG, "Unable to launch main Activity: $targetActivity", error)
            appendRecoveryLog(
                "Recovery launch failed for $targetActivity\n" + Log.getStackTraceString(error)
            )
            showDiagnosticLogs()
            false
        }
    }

    private fun appendRecoveryLog(message: String) {
        runCatching {
            File(applicationContext.filesDir, DIAGNOSTIC_LOG_FILE)
                .appendText("${System.currentTimeMillis()} ERROR/CrashRecovery: $message\n")
        }.onFailure { Log.e(TAG, "Unable to append recovery diagnostic log", it) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val TAG = "ExambroDX.CrashRecovery"
        const val DIAGNOSTIC_LOG_FILE = "exambrodx-diagnostics.log"
        const val MAX_DISPLAY_CHARS = 48 * 1024
    }
}
