package org.exambrodx.crashrecovery

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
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
            .setNeutralButton("Send report", null)
            .setPositiveButton("Continue", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                showDiagnosticLogs()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                showReportChannelDialog()
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (continueToMainActivity(targetActivity)) dialog.dismiss()
            }
        }
        dialog.show()
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
    }

    private fun showReportChannelDialog() {
        val channels = arrayOf(
            "Email (${REPORT_RECIPIENT})",
            "WhatsApp primary (+62 852-7299-5674)",
            "WhatsApp backup (+62 819-2727-8410)"
        )
        AlertDialog.Builder(this)
            .setTitle("Send crash report to the developer")
            .setItems(channels) { _, selected ->
                when (selected) {
                    0 -> sendCrashReportEmail()
                    1 -> sendCrashReportWhatsApp(WHATSAPP_PRIMARY_NUMBER)
                    else -> sendCrashReportWhatsApp(WHATSAPP_BACKUP_NUMBER)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun crashReportLog(): String = runCatching {
        File(applicationContext.filesDir, DIAGNOSTIC_LOG_FILE)
            .takeIf { it.isFile }
            ?.readText()
            .orEmpty()
    }.getOrDefault("")

    private fun reportBody(logContent: String, maxChars: Int): String {
        val lines = logContent.lineSequence().filter { it.isNotBlank() }.toList()
        var start = maxOf(0, lines.size - INITIAL_LOG_LINES)
        while (true) {
            val json = renderReport(lines, start)
            if (json.length <= maxChars || lines.size - start <= MIN_LOG_LINES) {
                return json
            }
            start += maxOf(1, (lines.size - start) / 4)
        }
    }

    private fun renderReport(lines: List<String>, start: Int): String {
        val entries = org.json.JSONArray()
        for (line in lines.subList(start, lines.size)) {
            val match = LOG_ENTRY.matchEntire(line)
            if (match == null) {
                entries.put(org.json.JSONObject().put("raw", line))
            } else {
                entries.put(
                    org.json.JSONObject()
                        .put("timestamp", match.groupValues[1])
                        .put("level", match.groupValues[2])
                        .put("tag", match.groupValues[3].trim())
                        .put("message", match.groupValues[4])
                )
            }
        }
        return org.json.JSONObject()
            .put("reportType", "exambrodx-crash-report")
            .put("generatedAt", java.time.Instant.now().toString())
            .put("logTruncated", start > 0)
            .put(
                "app",
                org.json.JSONObject()
                    .put("version", appVersion())
                    .put("packageName", packageName)
            )
            .put(
                "device",
                org.json.JSONObject()
                    .put("manufacturer", Build.MANUFACTURER)
                    .put("model", Build.MODEL)
                    .put("androidRelease", Build.VERSION.RELEASE)
                    .put("apiLevel", Build.VERSION.SDK_INT)
            )
            .put("diagnostics", entries)
            .toString(2)
    }

    private fun sendCrashReportEmail() {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:").buildUpon()
                .appendQueryParameter("to", REPORT_RECIPIENT)
                .appendQueryParameter("subject", "ExambroDX crash report (${appVersion()})")
                .appendQueryParameter("body", reportBody(crashReportLog(), MAX_EMAIL_BODY_CHARS))
                .build()
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "No email app is available. The crash report remains stored locally.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun sendCrashReportWhatsApp(whatsappNumber: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://wa.me/$whatsappNumber?text=" +
                Uri.encode(reportBody(crashReportLog(), MAX_WHATSAPP_BODY_CHARS)))
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "WhatsApp is not installed. The crash report remains stored locally.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun appVersion(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")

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
        const val MAX_EMAIL_BODY_CHARS = 3_500
        const val MAX_WHATSAPP_BODY_CHARS = 2_000
        const val MIN_LOG_LINES = 5
        const val INITIAL_LOG_LINES = 60
        private val LOG_ENTRY = Regex("^(\\S+) (INFO|WARN|ERROR)/([^:]+): (.*)$")
        const val REPORT_RECIPIENT = "hypergarudatkj@gmail.com"
        const val WHATSAPP_PRIMARY_NUMBER = "6285272995674"
        const val WHATSAPP_BACKUP_NUMBER = "6281927278410"
    }
}
