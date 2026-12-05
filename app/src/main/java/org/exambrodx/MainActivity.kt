package org.exambrodx

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.res.ResourcesCompat
import androidx.activity.OnBackPressedCallback
import org.exambrodx.platform.ObscuredTouchPolicy
import org.exambrodx.platform.GeckoViewHost
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy
import org.mozilla.geckoview.GeckoSession

private const val EXTRA_OPEN_DIAGNOSTIC_LOGS = "org.exambrodx.OPEN_DIAGNOSTIC_LOGS"

/** In-memory only: Gecko session state can contain form data and is never persisted to disk. */
private data class RetainedBrowserState(
    val sessionState: GeckoSession.SessionState?,
    val allowedHosts: Set<String>,
    val examOrigin: ExamOrigin?
)

class MainActivity : ComponentActivity() {
    private lateinit var addressBar: EditText
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var browserSurface: FrameLayout
    private lateinit var geckoViewHost: GeckoViewHost
    private lateinit var logsPanel: LinearLayout
    private lateinit var logOutput: TextView
    private var examOrigin: ExamOrigin? = null
    private var allowedHosts: Set<String> = emptySet()
    private var isLogsTabVisible = false
    private lateinit var browserBackCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiagnosticLogStore.info(applicationContext, "MainActivity", "Activity created")
        val retained = lastCustomNonConfigurationInstance as? RetainedBrowserState
        allowedHosts = retained?.allowedHosts ?: getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty().toSet()
        examOrigin = retained?.examOrigin
        browserBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (::geckoViewHost.isInitialized && geckoViewHost.canGoBack()) {
                    geckoViewHost.goBack()
                } else {
                    finish()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, browserBackCallback)
        buildNativeInterface()
        configureBrowser(retained?.sessionState)
        if (intent.getBooleanExtra(EXTRA_OPEN_DIAGNOSTIC_LOGS, false)) {
            DiagnosticLogStore.info(applicationContext, "Recovery", "Opened diagnostic logs after crash recovery")
            showLogsTab(true)
        }
    }

    private fun buildNativeInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(248, 249, 252))
            setPadding(dp(12), dp(10), dp(12), dp(8))
        }
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tabBar.addView(actionButton("Browser") { showLogsTab(false) }, weightedButton())
        tabBar.addView(actionButton("Logs") { showLogsTab(true) }, weightedButton())

        val browserPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(248, 249, 252))
        }
        val heading = TextView(this).apply {
            text = "ExambroDX"
            textSize = 22f
            setTextColor(Color.rgb(20, 31, 50))
            contentDescription = "ExambroDX exam browser"
        }
        browserPanel.addView(heading, matchWrap())

        addressBar = EditText(this).apply {
            hint = "https://exam.example"
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            contentDescription = "Examination website address"
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    openAddress()
                    true
                } else false
            }
        }
        browserPanel.addView(addressBar, matchWrap())

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(actionButton("Open") { openAddress() }, weightedButton())
        actions.addView(actionButton("Back") { geckoViewHost.goBack() }, weightedButton())
        actions.addView(actionButton("Forward") { geckoViewHost.goForward() }, weightedButton())
        actions.addView(actionButton("Reload") { geckoViewHost.reload() }, weightedButton())
        browserPanel.addView(actions, matchWrap())

        browserPanel.addView(actionButton("Allowed hosts") { editAllowedHosts() }, matchWrap())
        browserPanel.addView(actionButton("Typography") { chooseTypeface() }, matchWrap())
        browserPanel.addView(actionButton("Clear website data") { confirmClearWebsiteData() }, matchWrap())

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            contentDescription = "Page loading progress"
        }
        browserPanel.addView(progressBar, matchWrap())

        statusText = TextView(this).apply {
            text = "Ready. Enter an HTTPS examination URL."
            textSize = 13f
            setTextColor(Color.rgb(55, 65, 81))
            setPadding(0, dp(5), 0, dp(5))
            contentDescription = "Browser status"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        browserPanel.addView(statusText, matchWrap())

        browserSurface = FrameLayout(this)
        browserPanel.addView(browserSurface, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val content = FrameLayout(this)
        content.addView(browserPanel, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        logsPanel = buildLogsPanel()
        logsPanel.visibility = View.GONE
        content.addView(logsPanel, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        root.addView(tabBar, matchWrap())
        root.addView(content, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
        applyNativeTypeface(root, selectedTypefaceResource())
    }

    private fun showLogsTab(showLogs: Boolean) {
        if (!::logsPanel.isInitialized) return
        isLogsTabVisible = showLogs
        if (::geckoViewHost.isInitialized) geckoViewHost.setHostActive(!showLogs && !isFinishing)
        logsPanel.visibility = if (showLogs) View.VISIBLE else View.GONE
        val browser = (logsPanel.parent as? ViewGroup)?.getChildAt(0)
        if (browser != null) browser.visibility = if (showLogs) View.GONE else View.VISIBLE
        if (showLogs) refreshLogs()
    }

    private fun buildLogsPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.rgb(15, 23, 42))
        }
        val heading = TextView(this).apply {
            text = "Diagnostic logs"
            textSize = 20f
            setTextColor(Color.WHITE)
            contentDescription = "Diagnostic logs tab"
        }
        panel.addView(heading, matchWrap())
        val description = TextView(this).apply {
            text = "Local ExambroDX events and saved crash reports. This is not the full Android system Logcat."
            textSize = 12f
            setTextColor(Color.LTGRAY)
        }
        panel.addView(description, matchWrap())
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionButton("Refresh") { refreshLogs() }, weightedButton())
        actions.addView(actionButton("Clear") {
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Clear diagnostic logs?")
                .setMessage("This deletes locally saved ExambroDX diagnostic entries.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    DiagnosticLogStore.clear(applicationContext)
                    refreshLogs()
                }
                .show()
        }, weightedButton())
        actions.addView(actionButton("Export") { exportLogs() }, weightedButton())
        panel.addView(actions, matchWrap())

        val scroll = ScrollView(this)
        logOutput = TextView(this).apply {
            text = "No diagnostic entries yet."
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.rgb(226, 232, 240))
            setTextIsSelectable(true)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            contentDescription = "Scrollable diagnostic log output"
        }
        scroll.addView(logOutput, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        panel.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        return panel
    }

    private fun refreshLogs() {
        if (::logOutput.isInitialized) {
            logOutput.text = DiagnosticLogStore.read(applicationContext)
                .ifBlank { "No diagnostic entries yet." }
        }
    }

    private fun exportLogs() {
        val content = DiagnosticLogStore.read(applicationContext)
        if (content.isBlank()) {
            Toast.makeText(this, "No logs to export.", Toast.LENGTH_SHORT).show()
            return
        }
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "ExambroDX diagnostic logs")
            putExtra(Intent.EXTRA_TEXT, content)
        }
        startActivity(Intent.createChooser(share, "Export diagnostic logs"))
    }

    private fun chooseTypeface() {
        val labels = arrayOf("SimpleX Sans", "Amarna", "Paperlogy", "Old Newspaper", "Orbix", "Toronto", "HS Luna Obscura")
        val resources = intArrayOf(
            R.font.simplex_sans, R.font.amarna, R.font.paperlogy,
            R.font.old_newspaper, R.font.orbix, R.font.toronto, R.font.hs_luna_obscura
        )
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        val selected = preferences.getInt(TYPEFACE_INDEX_KEY, 0).coerceIn(labels.indices)
        AlertDialog.Builder(this)
            .setTitle("Native interface font")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                preferences.edit().putInt(TYPEFACE_INDEX_KEY, which).apply()
                applyNativeTypeface(findViewById(android.R.id.content), resources[which])
                dialog.dismiss()
                Toast.makeText(this, labels[which] + " applied to the native interface.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun selectedTypefaceResource(): Int {
        val resources = intArrayOf(
            R.font.simplex_sans, R.font.amarna, R.font.paperlogy,
            R.font.old_newspaper, R.font.orbix, R.font.toronto, R.font.hs_luna_obscura
        )
        val index = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getInt(TYPEFACE_INDEX_KEY, 0).coerceIn(resources.indices)
        return resources[index]
    }

    private fun applyNativeTypeface(root: View, fontResource: Int) {
        val typeface = try {
            ResourcesCompat.getFont(this, fontResource)
                ?: throw android.content.res.Resources.NotFoundException("Font resource $fontResource resolved to null")
        } catch (error: android.content.res.Resources.NotFoundException) {
            val resourceName = runCatching { resources.getResourceName(fontResource) }
                .getOrDefault("0x" + fontResource.toString(16))
            DiagnosticLogStore.error(
                applicationContext,
                "Typography",
                "Unable to load native font resource $resourceName; using the system default.",
                error
            )
            android.graphics.Typeface.DEFAULT
        }

        fun apply(view: View) {
            if (view is TextView) view.typeface = typeface
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) apply(view.getChildAt(index))
            }
        }
        apply(root)
    }

    private fun configureBrowser(restoredState: GeckoSession.SessionState?) {
        geckoViewHost = GeckoViewHost(
            context = this,
            allowedHosts = { allowedHosts },
            listener = object : GeckoViewHost.Listener {
                override fun onLocationChanged(uri: String?) {
                    if (!uri.isNullOrBlank()) addressBar.setText(uri)
                }

                override fun onProgressChanged(progress: Int) {
                    progressBar.progress = progress
                    progressBar.visibility = if (progress in 1..99) View.VISIBLE else View.GONE
                    if (progress in 1..99) statusText.text = "Loading: $progress%"
                }

                override fun onPageStopped(success: Boolean) {
                    progressBar.visibility = View.GONE
                    statusText.text = if (success) {
                        "Page loaded. Exam website is hosted externally."
                    } else {
                        "Page load failed. Check the Logs tab for details."
                    }
                    browserBackCallback.isEnabled = geckoViewHost.canGoBack()
                }

                override fun onNavigationCapabilities(
                    canGoBack: Boolean,
                    canGoForward: Boolean
                ) {
                    browserBackCallback.isEnabled = canGoBack
                }

                override fun onLoadError(uri: String?, category: Int, code: Int) {
                    val securityFailure = category == org.mozilla.geckoview.WebRequestError.ERROR_CATEGORY_SECURITY
                    statusText.text = if (securityFailure) {
                        "Secure connection failed. Navigation was stopped."
                    } else {
                        "Page load failed. Check the Logs tab for details."
                    }
                    DiagnosticLogStore.warn(
                        applicationContext,
                        "GeckoView",
                        "Navigation load failed (category=$category, code=$code)"
                    )
                }

                override fun onNavigationBlocked(uri: String) {
                    statusText.text = "Blocked host or insecure frame navigation."
                    DiagnosticLogStore.warn(
                        applicationContext,
                        "GeckoView",
                        "Blocked frame navigation by URL policy"
                    )
                    Toast.makeText(
                        this@MainActivity,
                        "Host not allowlisted. Review Allowed hosts to add an exact hostname.",
                        Toast.LENGTH_LONG
                    ).show()
                }

                override fun onExternalResponseBlocked() {
                    statusText.text = "External downloads and responses are blocked."
                    DiagnosticLogStore.warn(
                        applicationContext,
                        "GeckoView",
                        "External response blocked; no download handler is enabled"
                    )
                }
            },
            restoredState = restoredState
        )
        browserSurface.addView(
            geckoViewHost,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }

    @Deprecated("Required by GeckoView's Activity-owned file prompt callback.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (::geckoViewHost.isInitialized &&
            geckoViewHost.onActivityResult(requestCode, resultCode, data)
        ) {
            statusText.text = if (resultCode == RESULT_OK) {
                "Exam attachment selection completed."
            } else {
                "File selection cancelled."
            }
        }
    }

    private fun confirmClearWebsiteData() {
        AlertDialog.Builder(this)
            .setTitle("Clear website data?")
            .setMessage(
                "This clears GeckoView site data and site settings for this app profile. " +
                    "You may be signed out of exam websites. Your locally saved allowed-host list will remain."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear data") { _, _ -> clearWebsiteData() }
            .show()
    }

    private fun clearWebsiteData() {
        statusText.text = "Clearing GeckoView website data…"
        geckoViewHost.stop()
        geckoViewHost.clearWebsiteData { success ->
            statusText.text = if (success) {
                "GeckoView website data cleared. Allowed hosts were kept."
            } else {
                "Unable to clear all GeckoView website data. Check Logs."
            }
            Toast.makeText(
                this,
                if (success) "Website data cleared." else "Website data clear failed.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun openAddress() {
        val parsed = ExamUrlPolicy.parseInitialUrl(addressBar.text.toString())
        if (parsed == null) {
            statusText.text = "Invalid address. Use a valid HTTPS URL on the default port."
            addressBar.error = "HTTPS URL required"
            return
        }
        addressBar.error = null
        examOrigin = parsed.second
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        allowedHosts = saved.toSet() + parsed.second.host
        statusText.text = "Opening " + parsed.second.host
        DiagnosticLogStore.info(applicationContext, "Navigation", "Opening HTTPS host: " + parsed.second.host)
        if (!geckoViewHost.load(parsed.first.toString())) {
            statusText.text = "Navigation blocked by the HTTPS host policy."
        }
    }

    private fun editAllowedHosts() {
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        val editor = EditText(this).apply {
            minLines = 4
            maxLines = 8
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            hint = "login.example.com\nexam-cdn.example.com"
            setText(saved.sorted().joinToString("\n"))
            contentDescription = "Exact HTTPS hostnames, one per line"
        }
        AlertDialog.Builder(this)
            .setTitle("Allowed HTTPS hosts")
            .setMessage("Add exact hostnames only, one per line. Wildcards, URL paths, ports, and HTTP are not accepted. Only add hosts you trust for this exam.")
            .setView(editor)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val parsedHosts = editor.text.toString()
                    .lineSequence()
                    .mapNotNull(ExamUrlPolicy::parseAllowedHost)
                    .toSet()
                getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putStringSet(ALLOWED_HOSTS_KEY, parsedHosts)
                    .apply()
                allowedHosts = parsedHosts + listOfNotNull(examOrigin?.host)
                statusText.text = "Saved " + parsedHosts.size + " exact allowed host(s)."
            }
            .show()
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            minHeight = dp(48)
            contentDescription = label
            setOnTouchListener { _, event ->
                val blocked = event.actionMasked == android.view.MotionEvent.ACTION_DOWN &&
                    ObscuredTouchPolicy.isObscured(event)
                if (blocked && ::statusText.isInitialized) {
                    statusText.text = "Touch ignored because Android marked it as obscured by another window."
                }
                blocked
            }
            setOnClickListener { action() }
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun weightedButton() = LinearLayout.LayoutParams(
        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        if (::geckoViewHost.isInitialized) geckoViewHost.setHostActive(!isLogsTabVisible)
    }

    override fun onPause() {
        if (::geckoViewHost.isInitialized) geckoViewHost.setHostActive(false)
        super.onPause()
    }

    override fun onRetainCustomNonConfigurationInstance(): Any? {
        if (!::geckoViewHost.isInitialized) return null
        return RetainedBrowserState(
            sessionState = geckoViewHost.retainedSessionState(),
            allowedHosts = allowedHosts.toSet(),
            examOrigin = examOrigin
        )
    }

    override fun onDestroy() {
        if (::geckoViewHost.isInitialized) {
            geckoViewHost.close()
            (geckoViewHost.parent as? ViewGroup)?.removeView(geckoViewHost)
        }
        super.onDestroy()
    }

    companion object {
        private const val PREFERENCES = "exambrodx_local_preferences"
        private const val ALLOWED_HOSTS_KEY = "allowed_exact_https_hosts"
        private const val TYPEFACE_INDEX_KEY = "native_typeface_index"
    }
}
