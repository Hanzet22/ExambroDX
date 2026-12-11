package org.exambrodx

import android.app.AlertDialog
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Shows only the bounded, app-private diagnostic events recorded by ExambroDX. */
class DiagnosticLogsActivity : ComponentActivity() {
    private lateinit var output: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiagnosticLogStore.info(applicationContext, "Diagnostics", "Local diagnostic history opened")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        root.addView(TextView(this).apply {
            text = "ExambroDX diagnostic logs"
            textSize = 21f
            contentDescription = "Diagnostic logs title"
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = "Local application events and Android process-exit metadata. This is not unrestricted system Logcat."
            textSize = 13f
        }, matchWrap())

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(Button(this@DiagnosticLogsActivity).apply {
            text = "Refresh"
            setOnClickListener { refresh() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        actions.addView(Button(this@DiagnosticLogsActivity).apply {
            text = "Clear"
            setOnClickListener {
                AlertDialog.Builder(this@DiagnosticLogsActivity)
                    .setTitle("Clear diagnostic logs?")
                    .setMessage("This removes locally stored ExambroDX diagnostic entries and saved traces.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Clear") { _, _ ->
                        DiagnosticLogStore.clear(applicationContext)
                        refresh()
                    }
                    .show()
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(actions, matchWrap())

        val reportActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        reportActions.addView(Button(this@DiagnosticLogsActivity).apply {
            text = "Email report"
            setOnClickListener {
                CrashReportSender.sendEmail(this@DiagnosticLogsActivity, DiagnosticLogStore.read(applicationContext))
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reportActions.addView(Button(this@DiagnosticLogsActivity).apply {
            text = "WhatsApp report"
            setOnClickListener {
                val log = DiagnosticLogStore.read(applicationContext)
                val labels = CrashReportSender.whatsappTargets.map { it.first }
                AlertDialog.Builder(this@DiagnosticLogsActivity)
                    .setTitle("Send crash report via WhatsApp")
                    .setItems(labels.toTypedArray()) { _, selected ->
                        CrashReportSender.sendWhatsApp(this@DiagnosticLogsActivity, log, CrashReportSender.whatsappTargets[selected].second)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(reportActions, matchWrap())

        val scroll = ScrollView(this)
        output = TextView(this).apply {
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
            contentDescription = "Scrollable local diagnostic log output"
        }
        scroll.addView(output, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
        refresh()
    }

    private fun refresh() {
        output.text = DiagnosticLogStore.read(applicationContext)
            .ifBlank { "No diagnostic entries have been recorded." }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
