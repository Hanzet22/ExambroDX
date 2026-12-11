package org.exambrodx

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/**
 * User-initiated crash report delivery to the developer. Email opens the
 * device mail client with a prefilled report; WhatsApp opens a chat via a
 * wa.me deep link. The report payload is pretty-printed JSON built from the
 * local diagnostic log; nothing leaves the device until the user sends it.
 * ExambroDX holds no SMTP credentials and runs no cloud service.
 */
internal object CrashReportSender {
    private const val RECIPIENT_EMAIL = "hypergarudatkj@gmail.com"
    private const val WHATSAPP_PRIMARY = "6285272995674"
    private const val WHATSAPP_BACKUP = "6281927278410"
    private const val MAX_EMAIL_BODY_CHARS = 3_500
    private const val MAX_WHATSAPP_BODY_CHARS = 2_000
    private const val MIN_LOG_LINES = 5
    private const val INITIAL_LOG_LINES = 60
    private val LOG_ENTRY = Regex("^(\\S+) (INFO|WARN|ERROR)/([^:]+): (.*)$")

    val whatsappTargets: List<Pair<String, String>> = listOf(
        "WhatsApp primary (+62 852-7299-5674)" to WHATSAPP_PRIMARY,
        "WhatsApp backup (+62 819-2727-8410)" to WHATSAPP_BACKUP
    )

    fun sendEmail(context: Context, logContent: String) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:").buildUpon()
                .appendQueryParameter("to", RECIPIENT_EMAIL)
                .appendQueryParameter("subject", "ExambroDX crash report (${appVersion(context)})")
                .appendQueryParameter("body", buildReportJson(context, logContent, MAX_EMAIL_BODY_CHARS))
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
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("https://wa.me/$whatsappNumber?text=" +
                Uri.encode(buildReportJson(context, logContent, MAX_WHATSAPP_BODY_CHARS)))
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

    private fun buildReportJson(context: Context, logContent: String, maxBodyChars: Int): String {
        val lines = logContent.lineSequence().filter { it.isNotBlank() }.toList()
        var start = maxOf(0, lines.size - INITIAL_LOG_LINES)
        while (true) {
            val json = renderReport(context, lines, start)
            if (json.length <= maxBodyChars || lines.size - start <= MIN_LOG_LINES) {
                return json
            }
            start += maxOf(1, (lines.size - start) / 4)
        }
    }

    private fun renderReport(context: Context, lines: List<String>, start: Int): String {
        val entries = JSONArray()
        for (line in lines.subList(start, lines.size)) {
            val match = LOG_ENTRY.matchEntire(line)
            if (match == null) {
                entries.put(JSONObject().put("raw", line))
            } else {
                entries.put(
                    JSONObject()
                        .put("timestamp", match.groupValues[1])
                        .put("level", match.groupValues[2])
                        .put("tag", match.groupValues[3].trim())
                        .put("message", match.groupValues[4])
                )
            }
        }
        return JSONObject()
            .put("reportType", "exambrodx-crash-report")
            .put("generatedAt", Instant.now().toString())
            .put("logTruncated", start > 0)
            .put(
                "app",
                JSONObject()
                    .put("version", appVersion(context))
                    .put("packageName", context.packageName)
            )
            .put(
                "device",
                JSONObject()
                    .put("manufacturer", Build.MANUFACTURER)
                    .put("model", Build.MODEL)
                    .put("androidRelease", Build.VERSION.RELEASE)
                    .put("apiLevel", Build.VERSION.SDK_INT)
            )
            .put("diagnostics", entries)
            .toString(2)
    }

    @Suppress("DEPRECATION")
    private fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")
}
