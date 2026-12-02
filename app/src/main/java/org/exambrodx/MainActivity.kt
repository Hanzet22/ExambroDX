package org.exambrodx

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.SafeBrowsingResponse
import android.webkit.ValueCallback
import android.webkit.WebStorage
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.activity.OnBackPressedCallback
import org.exambrodx.platform.ObscuredTouchPolicy
import org.exambrodx.platform.WebViewSettingsAdapter
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy

class MainActivity : ComponentActivity() {
    private lateinit var addressBar: EditText
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView
    private lateinit var logsPanel: LinearLayout
    private lateinit var logOutput: TextView
    private var examOrigin: ExamOrigin? = null
    private var allowedHosts: Set<String> = emptySet()
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var browserBackCallback: OnBackPressedCallback
    private var crashRecoveryCheckQueued = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiagnosticLogStore.install(applicationContext)
        CrashRecoveryTracker.initializeBaselineIfNeeded(applicationContext)
        DiagnosticLogStore.info(applicationContext, "MainActivity", "Activity created")
        browserBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (::webView.isInitialized && webView.canGoBack()) {
                    webView.goBack()
                } else {
                    finish()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, browserBackCallback)
        buildNativeInterface()
        configureBrowser()
    }

    override fun onPostResume() {
        super.onPostResume()
        if (crashRecoveryCheckQueued) return
        crashRecoveryCheckQueued = true

        // Wait until the Activity window is attached and the Activity is RESUMED.
        window.decorView.post {
            if (isFinishing || isDestroyed) return@post
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                crashRecoveryCheckQueued = false
                return@post
            }
            showCrashRecoveryIfNeeded()
        }
    }

    private fun showCrashRecoveryIfNeeded() {
        if (!CrashRecoveryTracker.consumeAndShouldShow(applicationContext)) return

        DiagnosticLogStore.warn(
            applicationContext,
            "CrashRecovery",
            "Two consecutive crashes detected for the main process; recovery dialog displayed"
        )
        AlertDialog.Builder(this)
            .setTitle("ExambroDX has stopped unexpectedly")
            .setMessage(
                "ExambroDX detected two consecutive application crashes. " +
                    "You can review or export the local diagnostic report before continuing."
            )
            .setPositiveButton("View logs") { _, _ -> showLogsTab(true) }
            .setNeutralButton("Export report") { _, _ -> exportLogs() }
            .setNegativeButton("Dismiss", null)
            .show()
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
        actions.addView(actionButton("Back") {
            if (webView.canGoBack()) webView.goBack()
        }, weightedButton())
        actions.addView(actionButton("Forward") {
            if (webView.canGoForward()) webView.goForward()
        }, weightedButton())
        actions.addView(actionButton("Reload") { webView.reload() }, weightedButton())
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

        webView = WebView(this)
        browserPanel.addView(webView, LinearLayout.LayoutParams(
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
        val typeface = resources.getFont(fontResource)
        fun apply(view: View) {
            if (view is TextView) view.typeface = typeface
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) apply(view.getChildAt(index))
            }
        }
        apply(root)
    }

    private fun configureBrowser() {
        WebViewSettingsAdapter.configure(webView)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                if (!request.isForMainFrame) return false
                if (ExamUrlPolicy.allowsMainFrameNavigation(
                        request.url.toString(), allowedHosts
                    )) return false
                statusText.text = "Blocked host or insecure top-level navigation."
                DiagnosticLogStore.warn(applicationContext, "WebView", "Blocked top-level navigation by URL policy")
                Toast.makeText(
                    this@MainActivity,
                    "Host not allowlisted. Review Allowed hosts to add an exact hostname.",
                    Toast.LENGTH_LONG
                ).show()
                return true
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                if (request.isForMainFrame) {
                    statusText.text = "Page load failed. Check the Logs tab for details."
                    DiagnosticLogStore.error(
                        applicationContext,
                        "WebView",
                        "Main-frame load failed with code ${error.errorCode}: ${error.description}"
                    )
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: android.webkit.WebResourceResponse
            ) {
                if (request.isForMainFrame) {
                    DiagnosticLogStore.warn(
                        applicationContext,
                        "WebView",
                        "Main-frame HTTP response status: ${errorResponse.statusCode}"
                    )
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: android.net.http.SslError
            ) {
                handler.cancel()
                statusText.text = "Secure connection failed. Navigation was cancelled."
                DiagnosticLogStore.warn(applicationContext, "WebView", "TLS error; navigation cancelled")
            }

            override fun onPageFinished(view: WebView, url: String) {
                statusText.text = "Page loaded. Exam website is hosted externally."
                DiagnosticLogStore.info(applicationContext, "WebView", "Main frame finished loading")
                browserBackCallback.isEnabled = view.canGoBack()
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
                DiagnosticLogStore.warn(applicationContext, "SafeBrowsing", "Unsafe destination blocked")
                statusText.text = "Unsafe destination blocked by Safe Browsing."
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                if (newProgress in 1..99) statusText.text = "Loading: " + newProgress + "%"
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: WebChromeClient.FileChooserParams
            ): Boolean {
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = filePathCallback
                launchDocumentPicker(fileChooserParams)
                return true
            }
        }
    }

    private fun launchDocumentPicker(params: WebChromeClient.FileChooserParams) {
        val acceptedTypes = params.acceptTypes
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.contains('/') && !it.contains(' ') && !it.contains(';') }
            .distinct()
            .toTypedArray()
        val allowMultiple = params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = if (acceptedTypes.size == 1) acceptedTypes[0] else "*/*"
            if (acceptedTypes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, acceptedTypes)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
        }
        try {
            startActivityForResult(
                Intent.createChooser(picker, "Choose exam attachment"),
                FILE_CHOOSER_REQUEST
            )
        } catch (_: ActivityNotFoundException) {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            statusText.text = "No compatible document picker is available."
        }
    }

    @Deprecated("Required for the platform document-picker result on this Activity base class.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != FILE_CHOOSER_REQUEST) return
        val selectedUris = if (resultCode == RESULT_OK && data != null) {
            val candidates = buildList {
                data.clipData?.let { clip ->
                    for (index in 0 until clip.itemCount) add(clip.getItemAt(index).uri)
                } ?: data.data?.let { add(it) }
            }
            candidates.filter { it.scheme == "content" }
                .distinct()
                .toTypedArray()
                .takeIf { it.isNotEmpty() }
        } else null
        pendingFileCallback?.onReceiveValue(selectedUris)
        pendingFileCallback = null
        statusText.text = if (selectedUris == null) {
            "File selection cancelled."
        } else {
            "Selected " + selectedUris.size + " attachment(s)."
        }
    }

    private fun confirmClearWebsiteData() {
        AlertDialog.Builder(this)
            .setTitle("Clear website data?")
            .setMessage(
                "This removes WebView cookies, cached files, form data, site storage, and session history. " +
                    "You may be signed out of exam websites. Your locally saved allowed-host list will remain."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear data") { _, _ -> clearWebsiteData() }
            .show()
    }

    private fun clearWebsiteData() {
        webView.stopLoading()
        webView.clearCache(true)
        webView.clearHistory()
        webView.clearFormData()
        webView.clearSslPreferences()
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
            runOnUiThread {
                statusText.text = "Website data cleared. Allowed hosts were kept."
                Toast.makeText(this, "Website data cleared.", Toast.LENGTH_SHORT).show()
            }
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
        webView.loadUrl(parsed.first.toString())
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

    override fun onDestroy() {
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.webChromeClient = null
            webView.webViewClient = WebViewClient()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val PREFERENCES = "exambrodx_local_preferences"
        private const val ALLOWED_HOSTS_KEY = "allowed_exact_https_hosts"
        private const val TYPEFACE_INDEX_KEY = "native_typeface_index"
        private const val FILE_CHOOSER_REQUEST = 4102
    }
}
