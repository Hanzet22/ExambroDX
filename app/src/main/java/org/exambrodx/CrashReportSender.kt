package org.exambrodx

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast

/**
 * User-initiated crash report delivery to the developer. Email opens the
 * device mail client with a prefilled report; WhatsApp opens a chat via a
 * wa.me deep link. No report leaves the device until the user sends it;
 * ExambroDX holds no SMTP credentials and runs no cloud service.
 */
internal object CrashReportSender {
    private const val RECIPIENT_EMAIL = "hypergarudatkj@gmail.com"
    private const val WHATSAPP_PRIMARY = "6285272995674"
    private const val WHATSAPP_BACKUP = "6281927278410"
    private const val MAX_EMAIL_BODY_CHARS = 3_500
    private const val MAX_WHATSAPP_BODY_CHARS = 2_000

    val whatsappTargets: List<Pair<String, String>> = listOf(
        "WhatsApp primary (+62 852-7299-5674)" to WHATSAPP_PRIMARY,
        "WhatsApp backup (+62 819-2727-8410)" to WHATSAPP_BACKUP
    )

    fun sendEmail(context: Context, logContent: String) {
        val subject = "ExambroDX crash report (${appVersion(context)})"
        val body = buildString {
            appendLine(header(context))
            appendLine()
            appendLine("---- Local diagnostic log tail ----")
            appendLine(logContent.takeLast(MAX_EMAIL_BODY_CHARS))
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:").buildUpon()
                .appendQueryParameter("to", RECIPIENT_EMAIL)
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

    fun sendWhatsApp(context: Context, logContent: String, whatsappNumber: String) {
        val body = buildString {
            appendLine(header(context))
            appendLine()
            appendLine("---- Local diagnostic log tail ----")
            appendLine(logContent.takeLast(MAX_WHATSAPP_BODY_CHARS))
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://wa.me/$whatsappNumber?text=${Uri.encode(body)}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "WhatsApp is not installed. The crash report remains stored locally.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun header(context: Context): String = buildString {
        appendLine("ExambroDX crash report")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        append("App version: ${appVersion(context)}")
    }

    @Suppress("DEPRECATION")
    private fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")
}
