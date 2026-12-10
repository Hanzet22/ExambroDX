package org.exambrodx

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast

/**
 * Opens the user's email client with a prefilled crash report drawn from the
 * local diagnostic log. No crash data leaves the device until the user sends
 * the message; ExambroDX holds no SMTP credentials and no cloud service.
 */
internal object CrashReportEmail {
    private const val RECIPIENT = "hypergarudatkj@gmail.com"
    private const val MAX_BODY_CHARS = 3_500

    fun send(context: Context, logContent: String) {
        val subject = "ExambroDX crash report (${appVersion(context)})"
        val body = buildString {
            appendLine("ExambroDX crash report")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("App version: ${appVersion(context)}")
            appendLine()
            appendLine("---- Local diagnostic log tail ----")
            appendLine(logContent.takeLast(MAX_BODY_CHARS))
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:").buildUpon()
                .appendQueryParameter("to", RECIPIENT)
                .appendQueryParameter("subject", subject)
                .appendQueryParameter("body", body)
                .build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "No email app is available. The crash report remains stored locally.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")
}
