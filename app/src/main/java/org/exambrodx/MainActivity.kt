package org.exambrodx

import android.app.ActivityManager
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.ValueCallback
import android.webkit.WebStorage
import android.webkit.WebViewDatabase
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.function.Consumer
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.OnBackPressedCallback
import org.exambrodx.platform.WebViewSettingsAdapter
import org.exambrodx.security.ExamEnvironmentPolicy
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy
import org.exambrodx.security.RustUrlPolicy

class MainActivity : ComponentActivity() {
    private lateinit var addressBar: EditText
    private lateinit var statusText: TextView
    private lateinit var dnsStatusText: TextView
    private lateinit var sessionStateText: TextView
    private lateinit var environmentStatusText: TextView
    private lateinit var focusModeButton: Button
    private var focusModeEnabled = false
    private var screenRecordingCallbackRegistered = false
    private var screenRecordingState: Int? = null
    private var screenRecordingDetectionFailed = false
    private val screenRecordingCallback = Consumer<Int> { state ->
        runOnUiThread {
            screenRecordingState = state
            refreshEnvironmentStatus()
            if (examSessionController.isActive &&
                state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE) {
                statusText.text =
                    "Android reports that ExambroDX is visible in a screen recording."
            }
        }
    }
    private val examSessionController = org.exambrodx.session.ExamSessionController()
    private lateinit var connectivityManager: ConnectivityManager
    private var dnsCallbackRegistered = false
    private val dnsNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshDnsStatus()
        override fun onLost(network: Network) = refreshDnsStatus()
        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = refreshDnsStatus()
    }
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView
    private var browserEngineAvailable = false
    private var webViewDestroyed = false
    private var examOrigin: ExamOrigin? = null
    private var isEndingSession = false
    private var allowedHosts: Set<String> = emptySet()
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private val documentPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        handleDocumentPickerResult(result.resultCode, result.data)
    }
    private lateinit var browserBackCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        browserBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (isEndingSession) {
                    statusText.text = "Please wait while exam session data is cleared."
                } else if (browserEngineAvailable && ::webView.isInitialized && webView.canGoBack()) {
                    webView.goBack()
                } else if (examSessionController.isActive) {
                    statusText.text = "End the exam session before leaving the browser."
                } else {
                    finish()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, browserBackCallback)
        buildNativeInterface()
        configureBrowser()
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        refreshDnsStatus()
        restoreSavedSessionState(savedInstanceState)
        if (hasInterruptedSessionMarker() &&
            !examSessionController.isActive &&
            !isEndingSession
        ) {
            // Saved Activity state may be absent or stale. If it did not
            // restore a valid active session or an in-progress cleanup, fail closed.
            recoverInterruptedSession()
        }
        if (savedInstanceState?.getBoolean(STATE_FOCUS_MODE) == true) {
            setFocusedFullscreen(true, updateStatus = false)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (examSessionController.isActive) {
            outState.putBoolean(STATE_SESSION_ACTIVE, true)
            outState.putString(STATE_EXAM_URL, addressBar.text.toString())
            outState.putString(STATE_EXAM_HOST, examSessionController.snapshot.host)
        }
        if (isEndingSession) {
            outState.putBoolean(STATE_SESSION_CLEARING, true)
        }
        outState.putBoolean(STATE_FOCUS_MODE, focusModeEnabled)
    }

    /**
     * A persistent marker lets a cold launch detect that the previous process
     * ended while an exam session was active. Recovery is fail-closed: clear
     * WebView site data before unlocking the browser for a new session.
     */
    private fun hasInterruptedSessionMarker(): Boolean =
        getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getBoolean(SESSION_RECOVERY_REQUIRED_KEY, false)

    private fun clearInterruptedSessionMarker(): Boolean =
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
            .remove(SESSION_RECOVERY_REQUIRED_KEY)
            .commit()

    private fun recoverInterruptedSession() {
        isEndingSession = true
        addressBar.isEnabled = false
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        sessionStateText.text = "Session: recovery — clearing website data"
        statusText.text = "An earlier exam session did not finish normally. Clearing website data before reopening the browser."
        clearWebsiteData {
            if (!clearInterruptedSessionMarker()) {
                statusText.text = "Recovery cleanup finished, but its recovery marker could not be cleared. Keep ExambroDX open and retry."
                return@clearWebsiteData
            }
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            isEndingSession = false
            addressBar.isEnabled = true
            sessionStateText.text = "Session: ended — recovered"
            browserBackCallback.isEnabled =
                browserEngineAvailable && ::webView.isInitialized && webView.canGoBack()
            refreshEnvironmentStatus()
        }
    }

    private fun restoreSavedSessionState(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) return

        if (savedInstanceState.getBoolean(STATE_SESSION_CLEARING)) {
            isEndingSession = true
            addressBar.isEnabled = false
            // Preserve exam-window protection while a recreated Activity resumes cleanup.
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            sessionStateText.text = "Session: ended — clearing website data"
            statusText.text = "Resuming exam-session data cleanup."
            clearWebsiteData {
                if (!clearInterruptedSessionMarker()) {
                    statusText.text = "Website data was cleared, but recovery state could not be saved. Keep ExambroDX open and retry cleanup."
                    return@clearWebsiteData
                }
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                isEndingSession = false
                addressBar.isEnabled = true
                sessionStateText.text = "Session: ended"
                browserBackCallback.isEnabled = webView.canGoBack()
                refreshEnvironmentStatus()
            }
            return
        }

        if (!savedInstanceState.getBoolean(STATE_SESSION_ACTIVE)) return
        if (!browserEngineAvailable || !::webView.isInitialized) {
            statusText.text = "The previous exam session cannot be restored because Android System WebView is unavailable."
            return
        }

        val savedUrl = savedInstanceState.getString(STATE_EXAM_URL)
        val savedHost = savedInstanceState.getString(STATE_EXAM_HOST)
        val parsed = savedUrl?.let(ExamUrlPolicy::parseInitialUrl)
        if (parsed == null || savedHost.isNullOrBlank() || parsed.second.host != savedHost) {
            statusText.text = "Previous exam session could not be safely restored. Reopen the exam page."
            return
        }

        val savedHosts = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        allowedHosts = savedHosts.toSet() + parsed.second.host
        if (!RustUrlPolicy.allowsMainFrameNavigation(parsed.first.toString(), allowedHosts)) {
            statusText.text = "Saved exam address failed validation. Reopen the exam page."
            return
        }
        if (!examSessionController.start(parsed.second.host)) {
            statusText.text = "Previous exam session state could not be restored."
            return
        }

        examOrigin = parsed.second
        addressBar.setText(parsed.first.toString())
        addressBar.isEnabled = false
        browserBackCallback.isEnabled = true
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        sessionStateText.text = "Session: active — ${parsed.second.host}"
        statusText.text = "Restoring the active exam session."
        refreshEnvironmentStatus()
        try {
            webView.loadUrl(parsed.first.toString())
        } catch (_: RuntimeException) {
            showBrowserUnavailable(
                webView,
                "Android System WebView failed while restoring the exam page. End the session and restart ExambroDX."
            )
        }
    }

    override fun onStart() {
        super.onStart()
        if (!dnsCallbackRegistered) {
            try {
                connectivityManager.registerDefaultNetworkCallback(dnsNetworkCallback)
                dnsCallbackRegistered = true
            } catch (_: RuntimeException) {
                dnsStatusText.text = "DNS: Android system resolver status unavailable."
            }
        }
        refreshDnsStatus()
        if (examSessionController.isActive) registerScreenRecordingDetection()
        refreshEnvironmentStatus()
    }

    override fun onStop() {
        if (dnsCallbackRegistered) {
            try {
                connectivityManager.unregisterNetworkCallback(dnsNetworkCallback)
            } catch (_: RuntimeException) {
                // The callback may already have been removed by the platform.
            }
            dnsCallbackRegistered = false
        }
        unregisterScreenRecordingDetection()
        refreshEnvironmentStatus()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (focusModeEnabled) window.insetsController?.hide(WindowInsets.Type.systemBars())
            refreshEnvironmentStatus()
        }
    }

    private fun setFocusedFullscreen(enabled: Boolean, updateStatus: Boolean = true) {
        val controller = window.insetsController
        if (controller == null) {
            focusModeEnabled = false
            focusModeButton.text = "Enter focus mode"
            statusText.text = "System-bar visibility control is unavailable on this device."
            return
        }

        if (enabled) {
            controller.systemBarsBehavior =
                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsets.Type.systemBars())
        } else {
            controller.show(WindowInsets.Type.systemBars())
        }
        focusModeEnabled = enabled
        focusModeButton.text = if (enabled) "Exit focus mode" else "Enter focus mode"
        focusModeButton.contentDescription = focusModeButton.text
        refreshEnvironmentStatus()
        if (updateStatus) {
            statusText.text = if (enabled) {
                "Focus mode enabled. Swipe from a screen edge to temporarily reveal Android system bars."
            } else {
                "Focus mode disabled. Android system bars are visible."
            }
        }
    }

    private fun registerScreenRecordingDetection() {
        if (Build.VERSION.SDK_INT < 35 || screenRecordingCallbackRegistered) return
        try {
            val manager = getSystemService(WindowManager::class.java)
            screenRecordingState = manager.addScreenRecordingCallback(mainExecutor, screenRecordingCallback)
            screenRecordingCallbackRegistered = true
            screenRecordingDetectionFailed = false
        } catch (_: SecurityException) {
            screenRecordingState = null
            screenRecordingDetectionFailed = true
            statusText.text = "Android screen-recording detection permission is unavailable."
        } catch (_: RuntimeException) {
            screenRecordingState = null
            screenRecordingDetectionFailed = true
            statusText.text = "Android screen-recording detection is unavailable on this device."
        }
        refreshEnvironmentStatus()
    }

    private fun unregisterScreenRecordingDetection() {
        if (Build.VERSION.SDK_INT >= 35 && screenRecordingCallbackRegistered) {
            try {
                getSystemService(WindowManager::class.java).removeScreenRecordingCallback(screenRecordingCallback)
            } catch (_: RuntimeException) {
                // The callback may already have been removed during teardown.
            }
        }
        screenRecordingCallbackRegistered = false
        screenRecordingState = null
    }

    private fun refreshEnvironmentStatus() {
        if (!::environmentStatusText.isInitialized) return
        val lockTaskMode = getSystemService(ActivityManager::class.java).lockTaskModeState
        val lockTaskDescription = ExamEnvironmentPolicy.lockTaskModeLabel(lockTaskMode)
        val secureWindowEnabled = (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        val recordingDescription = when {
            Build.VERSION.SDK_INT < 35 -> "recording visibility signal unavailable (Android 15+ required)"
            screenRecordingDetectionFailed -> "recording visibility signal unavailable"
            screenRecordingCallbackRegistered -> ExamEnvironmentPolicy.screenRecordingLabel(screenRecordingState)
            examSessionController.isActive -> "recording visibility signal pending"
            else -> "recording visibility check available during an exam session"
        }
        environmentStatusText.text = "Environment: secure-window flag " +
            (if (secureWindowEnabled) "enabled" else "disabled") +
            "; focus mode " + (if (focusModeEnabled) "on" else "off") +
            "; device mode " + lockTaskDescription + "; " + recordingDescription + "."
    }

    private fun refreshDnsStatus() {
        if (!::connectivityManager.isInitialized || !::dnsStatusText.isInitialized) return
        val network = connectivityManager.activeNetwork
        val properties = network?.let(connectivityManager::getLinkProperties)
        val description = org.exambrodx.network.SystemDnsStatus.from(properties).description
        runOnUiThread {
            if (::dnsStatusText.isInitialized) dnsStatusText.text = description
        }
    }

    private fun buildNativeInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(248, 249, 252))
            setPadding(dp(12), dp(10), dp(12), dp(8))
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val controlsScroll = ScrollView(this).apply {
            isFillViewport = true
            addView(controls, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        val heading = TextView(this).apply {
            text = "ExambroDX"
            textSize = 22f
            setTextColor(Color.rgb(20, 31, 50))
            contentDescription = "ExambroDX exam browser"
        }
        controls.addView(heading, matchWrap())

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
        controls.addView(addressBar, matchWrap())

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(actionButton("Open") { openAddress() }, weightedButton())
        actions.addView(actionButton("Back") {
            if (!isEndingSession && browserEngineAvailable && webView.canGoBack()) webView.goBack()
        }, weightedButton())
        actions.addView(actionButton("Forward") {
            if (!isEndingSession && browserEngineAvailable && webView.canGoForward()) webView.goForward()
        }, weightedButton())
        actions.addView(actionButton("Reload") {
            if (!isEndingSession && browserEngineAvailable) webView.reload()
        }, weightedButton())
        actions.addView(actionButton("Stop") {
            if (!isEndingSession && browserEngineAvailable) {
                try {
                    webView.stopLoading()
                    statusText.text = "Page loading stopped."
                } catch (_: RuntimeException) {
                    statusText.text = "The browser renderer is unavailable. Restart ExambroDX to continue."
                } finally {
                    progressBar.visibility = View.GONE
                }
            }
        }, weightedButton())
        controls.addView(actions, matchWrap())

        controls.addView(actionButton("Allowed hosts") { editAllowedHosts() }, matchWrap())
        controls.addView(actionButton("Start exam session") { startExamSession() }, matchWrap())
        controls.addView(actionButton("End exam session") { confirmEndExamSession() }, matchWrap())
        focusModeButton = actionButton("Enter focus mode") {
            setFocusedFullscreen(!focusModeEnabled)
        }
        controls.addView(focusModeButton, matchWrap())
        sessionStateText = TextView(this).apply {
            text = "Session: idle"
            textSize = 12f
            setTextColor(Color.rgb(55, 65, 81))
            contentDescription = "Exam session state"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        controls.addView(sessionStateText, matchWrap())

        environmentStatusText = TextView(this).apply {
            text = "Environment: secure-window protection is requested only during an exam session."
            textSize = 12f
            setTextColor(Color.rgb(55, 65, 81))
            setPadding(0, dp(4), 0, dp(4))
            contentDescription = "Exam environment status"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        controls.addView(environmentStatusText, matchWrap())

        dnsStatusText = TextView(this).apply {
            text = "DNS: checking Android system resolver…"
            textSize = 12f
            setTextColor(Color.rgb(55, 65, 81))
            setPadding(0, dp(4), 0, dp(4))
            contentDescription = "Android system DNS and Private DNS status"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        controls.addView(dnsStatusText, matchWrap())
        controls.addView(actionButton("Clear website data") { confirmClearWebsiteData() }, matchWrap())

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            contentDescription = "Page loading progress"
        }
        controls.addView(progressBar, matchWrap())

        statusText = TextView(this).apply {
            text = "Ready. Enter an HTTPS examination URL."
            textSize = 13f
            setTextColor(Color.rgb(55, 65, 81))
            setPadding(0, dp(5), 0, dp(5))
            contentDescription = "Browser status"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        controls.addView(statusText, matchWrap())

        // Keep the native controls reachable on short and landscape displays.
        root.addView(controlsScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.42f
        ))

        val engineUnavailableMessage =
            "Android System WebView is unavailable. Enable or update a compatible provider, then restart ExambroDX."
        try {
            if (WebView.getCurrentWebViewPackage() == null) {
                throw IllegalStateException("No Android System WebView provider is available.")
            }
            webView = WebView(this)
            browserEngineAvailable = true
            root.addView(webView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.58f
            ))
        } catch (_: RuntimeException) {
            browserEngineAvailable = false
            statusText.text = engineUnavailableMessage
            root.addView(browserUnavailableView(engineUnavailableMessage), LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.58f
            ))
        }
        setContentView(root)
    }

    private fun browserUnavailableView(message: String): TextView =
        TextView(this).apply {
            text = message
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(55, 65, 81))
            setPadding(dp(16), dp(16), dp(16), dp(16))
            contentDescription = "Browser engine unavailable"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

    private fun showBrowserUnavailable(view: WebView, message: String) {
        val parent = view.parent as? ViewGroup
        val index = parent?.indexOfChild(view) ?: -1
        val params = view.layoutParams
        try {
            view.stopLoading()
        } catch (_: RuntimeException) {
            // The renderer may already be unavailable.
        }
        parent?.removeView(view)
        try {
            view.destroy()
        } catch (_: RuntimeException) {
            // Cleanup continues even if the provider has already torn down the view.
        }
        if (::webView.isInitialized && view === webView) {
            webViewDestroyed = true
        }
        if (parent != null && index >= 0) {
            parent.addView(browserUnavailableView(message), index, params)
        }
        browserEngineAvailable = false
        examOrigin = null
        try {
            pendingFileCallback?.onReceiveValue(null)
        } catch (_: RuntimeException) {
            // A dead renderer may already have detached the file chooser callback.
        } finally {
            pendingFileCallback = null
        }
        browserBackCallback.isEnabled = false
        statusText.text = message
    }

    private fun configureBrowser() {
        if (!browserEngineAvailable || !::webView.isInitialized) return
        try {
            WebViewSettingsAdapter.configure(webView)
        } catch (_: RuntimeException) {
            showBrowserUnavailable(
                webView,
                "Android System WebView could not initialize. Update or enable a compatible provider, then restart ExambroDX."
            )
            return
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                if (!request.isForMainFrame) return false
                if (RustUrlPolicy.allowsMainFrameNavigation(
                        request.url.toString(), allowedHosts
                    )) return false
                statusText.text = "Blocked host or insecure top-level navigation."
                Toast.makeText(
                    this@MainActivity,
                    "Host not allowlisted. Review Allowed hosts to add an exact hostname.",
                    Toast.LENGTH_LONG
                ).show()
                return true
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: android.net.http.SslError
            ) {
                handler.cancel()
                statusText.text = "Secure connection failed. Navigation was cancelled."
            }

            override fun onPageFinished(view: WebView, url: String) {
                statusText.text = "Page loaded. Exam website is hosted externally."
                browserBackCallback.isEnabled = examSessionController.isActive || view.canGoBack()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                if (request.isForMainFrame) {
                    statusText.text = "Page load failed. Check the connection and try again."
                    progressBar.visibility = View.GONE
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                response: android.webkit.WebResourceResponse
            ) {
                if (request.isForMainFrame && response.statusCode >= 400) {
                    statusText.text = "The exam website returned HTTP " + response.statusCode + "."
                }
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail
            ): Boolean {
                val reason = if (detail.didCrash()) "crashed" else "stopped unexpectedly"
                showBrowserUnavailable(
                    view,
                    "Android System WebView renderer $reason. End the session if one is active, then restart ExambroDX."
                )
                return true
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
                statusText.text = "Unsafe destination blocked by Safe Browsing."
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                // External exam pages receive no camera, microphone, or other WebView grants.
                request.deny()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                callback.invoke(origin, false, false)
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message
            ): Boolean = false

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
        webView.setDownloadListener(DownloadListener { _, _, _, _, _ ->
            statusText.text = "Downloads are disabled in this build."
            Toast.makeText(
                this@MainActivity,
                "Downloads are disabled. No file was downloaded.",
                Toast.LENGTH_LONG
            ).show()
        })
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
            documentPickerLauncher.launch(
                Intent.createChooser(picker, "Choose exam attachment")
            )
        } catch (_: ActivityNotFoundException) {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            statusText.text = "No compatible document picker is available."
        }
    }

    private fun handleDocumentPickerResult(resultCode: Int, data: Intent?) {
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

    private fun startExamSession() {
        if (isEndingSession) {
            statusText.text = "Please wait while previous session data is cleared."
            return
        }
        val origin = examOrigin
        if (origin == null) {
            statusText.text = "Open an allowed HTTPS exam website before starting a session."
            return
        }
        val addressOrigin = ExamUrlPolicy.parseInitialUrl(addressBar.text.toString())?.second
        if (addressOrigin != origin) {
            statusText.text = "The address has changed. Reopen the intended HTTPS exam host before starting."
            return
        }
        if (!examSessionController.start(origin.host)) {
            statusText.text = "An exam session is already active."
            return
        }
        val markerSaved = getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
            .putBoolean(SESSION_RECOVERY_REQUIRED_KEY, true)
            .commit()
        if (!markerSaved) {
            examSessionController.end()
            examSessionController.reset()
            statusText.text = "Could not persist session recovery protection. The exam session was not started."
            return
        }
        addressBar.isEnabled = false
        browserBackCallback.isEnabled = true
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        registerScreenRecordingDetection()
        refreshEnvironmentStatus()
        sessionStateText.text = "Session: active — ${origin.host}"
        statusText.text = "Exam session started. Android secure-window protection is requested; navigation remains host-limited."
    }

    private fun confirmEndExamSession() {
        if (!examSessionController.isActive) {
            statusText.text = "No active exam session."
            return
        }
        AlertDialog.Builder(this)
            .setTitle("End exam session?")
            .setMessage("This ends the local session and clears WebView cookies, cache, site storage, history, and HTTP authentication data. You may be signed out of the exam website.")
            .setNegativeButton("Continue session", null)
            .setPositiveButton("End session") { _, _ -> endExamSession() }
            .show()
    }

    private fun endExamSession() {
        if (!examSessionController.end()) return
        isEndingSession = true
        unregisterScreenRecordingDetection()
        if (browserEngineAvailable && ::webView.isInitialized && !webViewDestroyed) {
            try {
                webView.stopLoading()
                webView.loadData("", "text/html", "UTF-8")
            } catch (_: RuntimeException) {
                // Continue local website-data cleanup even if the renderer is no longer responsive.
            }
        }
        addressBar.isEnabled = false
        examOrigin = null
        sessionStateText.text = "Session: ended — clearing website data"
        statusText.text = "Exam session ended. Clearing website data."
        clearWebsiteData {
            if (!clearInterruptedSessionMarker()) {
                statusText.text = "Website data was cleared, but recovery state could not be saved. Keep ExambroDX open and retry cleanup."
                return@clearWebsiteData
            }
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            isEndingSession = false
            addressBar.isEnabled = true
            sessionStateText.text = "Session: ended"
            browserBackCallback.isEnabled =
                browserEngineAvailable && ::webView.isInitialized && webView.canGoBack()
            refreshEnvironmentStatus()
        }
    }

    private fun confirmClearWebsiteData() {
        if (isEndingSession) {
            statusText.text = "Please wait while exam session data is cleared."
            return
        }
        if (examSessionController.isActive) {
            statusText.text = "End the active exam session before clearing website data."
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Clear website data?")
            .setMessage(
                "This removes WebView cookies, cached files, form data, site storage, session history, and HTTP authentication data. " +
                    "You may be signed out of exam websites. Your locally saved allowed-host list will remain."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear data") { _, _ -> clearWebsiteData() }
            .show()
    }

    private fun clearWebsiteData(onComplete: (() -> Unit)? = null) {
        if (browserEngineAvailable && ::webView.isInitialized) {
            try {
                webView.stopLoading()
                webView.clearCache(true)
                webView.clearHistory()
                webView.clearFormData()
                webView.clearSslPreferences()
            } catch (_: RuntimeException) {
                // Continue clearing the provider-level site data where available.
            }
        }
        try {
            WebViewDatabase.getInstance(this).clearHttpAuthUsernamePassword()
        } catch (_: RuntimeException) {
            // Continue clearing other WebView data if HTTP-auth storage is unavailable.
        }
        try {
            WebStorage.getInstance().deleteAllData()
        } catch (_: RuntimeException) {
            // The WebView provider may be unavailable; cookie cleanup is still attempted.
        }

        val completeOnUiThread = {
            if (!isFinishing && !isDestroyed) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        statusText.text = "Website data cleared. Allowed hosts were kept."
                        Toast.makeText(this, "Website data cleared.", Toast.LENGTH_SHORT).show()
                        onComplete?.invoke()
                    }
                }
            }
        }
        try {
            CookieManager.getInstance().removeAllCookies {
                try {
                    CookieManager.getInstance().flush()
                } catch (_: RuntimeException) {
                    // The provider may have shut down during cleanup.
                }
                completeOnUiThread()
            }
        } catch (_: RuntimeException) {
            completeOnUiThread()
        }
    }

    private fun openAddress() {
        if (!browserEngineAvailable || !::webView.isInitialized) {
            statusText.text = "Android System WebView is unavailable. Enable or update a compatible provider, then restart ExambroDX."
            return
        }
        if (isEndingSession) {
            statusText.text = "Please wait while exam session data is cleared."
            return
        }
        if (examSessionController.isActive) {
            statusText.text = "End the active exam session before changing the address."
            return
        }
        if (examSessionController.phase == org.exambrodx.session.ExamSessionPhase.ENDED) {
            examSessionController.reset()
            sessionStateText.text = "Session: idle"
        }
        val parsed = ExamUrlPolicy.parseInitialUrl(addressBar.text.toString())
        if (parsed == null) {
            examOrigin = null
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
        try {
            webView.loadUrl(parsed.first.toString())
        } catch (_: RuntimeException) {
            showBrowserUnavailable(
                webView,
                "Android System WebView failed while opening the page. Update or enable a compatible provider, then restart ExambroDX."
            )
        }
    }

    private fun editAllowedHosts() {
        if (isEndingSession) {
            statusText.text = "Please wait while exam session data is cleared."
            return
        }
        if (examSessionController.isActive) {
            statusText.text = "Allowed hosts cannot be edited during an active exam session."
            return
        }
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
                val entries = editor.text.toString()
                    .lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toList()
                val invalidCount = entries.count { ExamUrlPolicy.parseAllowedHost(it) == null }
                if (invalidCount > 0) {
                    statusText.text =
                        "Allowed hosts were not saved. $invalidCount invalid hostname(s); use exact ASCII DNS names."
                    Toast.makeText(
                        this,
                        "No changes saved: correct the invalid hostname entries first.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setPositiveButton
                }
                val parsedHosts = entries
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
        unregisterScreenRecordingDetection()
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        if (::webView.isInitialized && !webViewDestroyed) {
            try {
                webView.stopLoading()
                webView.webChromeClient = null
                webView.webViewClient = WebViewClient()
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.destroy()
            } catch (_: RuntimeException) {
                // Provider teardown may already have invalidated the WebView surface.
            } finally {
                webViewDestroyed = true
            }
        }
        super.onDestroy()
    }

    companion object {
        private const val PREFERENCES = "exambrodx_local_preferences"
        private const val ALLOWED_HOSTS_KEY = "allowed_exact_https_hosts"
        private const val SESSION_RECOVERY_REQUIRED_KEY = "session_recovery_required"
        private const val STATE_SESSION_ACTIVE = "state_session_active"
        private const val STATE_SESSION_CLEARING = "state_session_clearing"
        private const val STATE_EXAM_URL = "state_exam_url"
        private const val STATE_EXAM_HOST = "state_exam_host"
        private const val STATE_FOCUS_MODE = "state_focused_fullscreen"
    }
}
