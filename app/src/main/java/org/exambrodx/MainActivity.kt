package org.exambrodx

import android.app.ActivityManager
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import java.io.ByteArrayInputStream
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.text.InputType
import android.view.Gravity
import android.widget.FrameLayout
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SafeBrowsingResponse
import android.webkit.ValueCallback
import android.webkit.WebStorage
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.concurrent.Executors
import org.exambrodx.platform.WebViewSettingsAdapter
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy
import org.exambrodx.security.NativeExamUrlPolicy
import org.exambrodx.security.QrCodeDecoder

class MainActivity : ComponentActivity() {
    private lateinit var addressBar: EditText
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView
    private var browserRoot: LinearLayout? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var customViewWasFullscreen = false
    private var examOrigin: ExamOrigin? = null
    @Volatile private var allowedHosts: Set<String> = emptySet()
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var browserBackCallback: OnBackPressedCallback
    private lateinit var fullscreenButton: Button
    private lateinit var focusModeButton: Button
    private var screenCaptureProtectionEnabled = false
    private var preservePageStateEnabled = false
    private var fullscreenEnabled = false
    private var mainFrameLoadError: String? = null
    private lateinit var documentPickerLauncher: ActivityResultLauncher<Intent>
    private lateinit var qrImagePickerLauncher: ActivityResultLauncher<String>
    private val qrDecodeExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        screenCaptureProtectionEnabled = preferences.getBoolean(SCREEN_CAPTURE_PROTECTION_KEY, false)
        preservePageStateEnabled = preferences.getBoolean(PRESERVE_PAGE_STATE_KEY, false)
        applyScreenCaptureProtection()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        documentPickerLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            handleDocumentPickerResult(result.resultCode, result.data)
        }
        qrImagePickerLauncher = registerForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            handleQrImageSelection(uri)
        }
        browserBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (customView != null) {
                    exitWebFullscreen()
                    return
                }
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
        restoreBrowserState(savedInstanceState)
    }

    private fun buildNativeInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.app_background))
            setPadding(dp(12), dp(10), dp(12), dp(8))
        }
        val baseLeft = dp(12)
        val baseTop = dp(10)
        val baseRight = dp(12)
        val baseBottom = dp(8)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safeInsets = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            view.setPadding(
                baseLeft + safeInsets.left,
                baseTop + safeInsets.top,
                baseRight + safeInsets.right,
                baseBottom + maxOf(safeInsets.bottom, imeBottom)
            )
            insets
        }
        val heading = TextView(this).apply {
            text = "ExambroDX"
            textSize = 22f
            setTextColor(getColor(R.color.app_text))
            contentDescription = "ExambroDX exam browser"
        }
        root.addView(heading, matchWrap())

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
        root.addView(addressBar, matchWrap())

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(actionButton("Open") { openAddress() }, weightedButton())
        actions.addView(actionButton("Back") {
            if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        }, weightedButton())
        actions.addView(actionButton("Forward") {
            if (::webView.isInitialized && webView.canGoForward()) webView.goForward()
        }, weightedButton())
        actions.addView(actionButton("Reload") {
            if (::webView.isInitialized) webView.reload()
        }, weightedButton())
        actions.addView(actionButton("Stop") {
            if (::webView.isInitialized) webView.stopLoading()
            progressBar.visibility = View.GONE
            statusText.text = "Page loading stopped."
        }, weightedButton())
        root.addView(actions, matchWrap())

        val focusActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fullscreenButton = actionButton("Enter fullscreen") { toggleFullscreen() }
        focusModeButton = actionButton("Focus mode") { showFocusModeDialog() }
        focusActions.addView(fullscreenButton, weightedButton())
        focusActions.addView(focusModeButton, weightedButton())
        root.addView(focusActions, matchWrap())
        root.addView(actionButton("More tools") { showMoreToolsDialog() }, matchWrap())

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            contentDescription = "Page loading progress"
        }
        root.addView(progressBar, matchWrap())

        statusText = TextView(this).apply {
            text = "Ready. Enter an HTTPS examination URL."
            textSize = 13f
            setTextColor(getColor(R.color.app_muted))
            setPadding(0, dp(5), 0, dp(5))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(statusText, matchWrap())

        val browser = try {
            WebView(this)
        } catch (_: RuntimeException) {
            statusText.text = "Android System WebView is unavailable. Update or enable the system WebView provider, then reopen ExambroDX."
            val unavailableMessage = TextView(this).apply {
                text = "This device cannot create an Android WebView right now. ExambroDX needs an enabled, up-to-date Android System WebView provider."
                textSize = 16f
                setTextColor(getColor(R.color.app_text))
                setPadding(dp(12), dp(20), dp(12), dp(20))
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            root.addView(unavailableMessage, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ))
            setContentView(root)
            ViewCompat.requestApplyInsets(root)
            return
        }
        webView = browser
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
        browserRoot = root
        val isNightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        WindowInsetsControllerCompat(window, root).apply {
            isAppearanceLightStatusBars = !isNightMode
            isAppearanceLightNavigationBars = !isNightMode
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun configureBrowser() {
        if (!::webView.isInitialized) return
        WebViewSettingsAdapter.configure(webView)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                if (!request.isForMainFrame) return false
                if (allowsMainFrameNavigation(request.url.toString())) return false
                statusText.text = "Blocked host or insecure top-level navigation."
                Toast.makeText(
                    this@MainActivity,
                    "Host not allowlisted. Review Allowed hosts to add an exact hostname.",
                    Toast.LENGTH_LONG
                ).show()
                return true
            }

            // Defense in depth for main-frame resource requests. Android documents that
            // shouldOverrideUrlLoading is not called for POST, while shouldInterceptRequest
            // sees only the initial URL in a redirect chain. This is not a network firewall;
            // the exam provider must enforce origin and session rules server-side.
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): android.webkit.WebResourceResponse? {
                if (
                    request.isForMainFrame &&
                    !allowsMainFrameNavigation(request.url.toString())
                ) {
                    return blockedNavigationResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (!allowsMainFrameNavigation(url)) {
                    mainFrameLoadError = "Blocked top-level navigation outside the exact-host allowlist."
                    statusText.text = mainFrameLoadError
                    view.stopLoading()
                    return
                }
                mainFrameLoadError = null
                statusText.text = "Connecting to secure examination website…"
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (!request.isForMainFrame) return
                if (mainFrameLoadError?.startsWith("Blocked top-level navigation") == true) return
                mainFrameLoadError = "Page could not load. Check the connection and retry."
                statusText.text = mainFrameLoadError
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: android.webkit.WebResourceResponse
            ) {
                if (
                    request.isForMainFrame &&
                    errorResponse.statusCode >= 400 &&
                    mainFrameLoadError?.startsWith("Blocked top-level navigation") != true
                ) {
                    mainFrameLoadError = "The website returned HTTP " + errorResponse.statusCode + "."
                    statusText.text = mainFrameLoadError
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: android.net.http.SslError
            ) {
                handler.cancel()
                mainFrameLoadError = "Secure connection failed. Navigation was cancelled."
                statusText.text = mainFrameLoadError
            }

            override fun onPageFinished(view: WebView, url: String) {
                statusText.text = mainFrameLoadError
                    ?: "Page loaded. Exam website is hosted externally."
                browserBackCallback.isEnabled = view.canGoBack()
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: android.webkit.RenderProcessGoneDetail
            ): Boolean {
                return recoverWebViewRenderer(view, detail.didCrash())
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
                mainFrameLoadError = "Unsafe destination blocked by Safe Browsing."
                statusText.text = mainFrameLoadError
            }
        }
        webView.setDownloadListener { _, _, _, _, _ ->
            statusText.text = "Download blocked. Download support is disabled until redirect-safe handling is implemented."
            Toast.makeText(
                this@MainActivity,
                "Downloads are currently disabled.",
                Toast.LENGTH_LONG
            ).show()
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(
                view: View,
                callback: WebChromeClient.CustomViewCallback
            ) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                val content = findViewById<FrameLayout>(android.R.id.content)
                customView = view
                customViewCallback = callback
                customViewWasFullscreen = fullscreenEnabled
                browserRoot?.visibility = View.GONE
                content.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                WindowInsetsControllerCompat(window, view).apply {
                    systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
                fullscreenEnabled = true
                browserBackCallback.isEnabled = true
                statusText.text = "Exam page entered fullscreen. Press Back to exit."
            }

            override fun onHideCustomView() {
                exitWebFullscreen()
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                // External exam pages receive no camera/microphone capability by default.
                request.deny()
                statusText.text = "A website requested device access. Device permissions are disabled."
            }

            override fun onPermissionRequestCanceled(request: PermissionRequest) {
                statusText.text = "Website device-access request cancelled."
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                callback.invoke(origin, false, false)
                statusText.text = "Location access is disabled."
            }

            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: WebChromeClient.FileChooserParams
            ): Boolean {
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = null

                if (
                    fileChooserParams.mode != WebChromeClient.FileChooserParams.MODE_OPEN &&
                    fileChooserParams.mode != WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
                ) {
                    filePathCallback.onReceiveValue(null)
                    statusText.text = "This file request mode is unsupported. Only read-only file attachments are allowed."
                    return true
                }

                pendingFileCallback = filePathCallback
                statusText.text = "Choose an attachment using the Android document picker."
                launchDocumentPicker(fileChooserParams)
                return true
            }
        }
    }

    private fun exitWebFullscreen() {
        val activeView = customView ?: return
        val callback = customViewCallback
        customView = null
        customViewCallback = null
        (activeView.parent as? ViewGroup)?.removeView(activeView)
        browserRoot?.visibility = View.VISIBLE
        fullscreenEnabled = customViewWasFullscreen
        val controller = WindowInsetsControllerCompat(
            window,
            browserRoot ?: window.decorView
        )
        if (fullscreenEnabled) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        if (::fullscreenButton.isInitialized) {
            fullscreenButton.text = if (fullscreenEnabled) "Exit fullscreen" else "Enter fullscreen"
            fullscreenButton.contentDescription =
                if (fullscreenEnabled) "Exit fullscreen presentation" else "Enter fullscreen presentation"
        }
        callback?.onCustomViewHidden()
        if (::webView.isInitialized) {
            browserBackCallback.isEnabled = webView.canGoBack()
        }
        if (::statusText.isInitialized) {
            statusText.text = "Exam page fullscreen closed."
        }
    }

    private fun recoverWebViewRenderer(view: WebView, didCrash: Boolean): Boolean {
        if (customView != null) exitWebFullscreen()
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        val parent = view.parent as? ViewGroup
        val childIndex = parent?.indexOfChild(view) ?: -1
        val layoutParams = view.layoutParams
        parent?.removeView(view)
        view.stopLoading()
        view.webChromeClient = null
        view.setDownloadListener(null)
        view.webViewClient = WebViewClient()
        view.destroy()

        if (parent == null || childIndex < 0) {
            statusText.text = "Browser renderer stopped. Reopen the examination page."
            browserBackCallback.isEnabled = false
            return true
        }

        val replacement = try {
            WebView(this)
        } catch (_: RuntimeException) {
            statusText.text = "Browser renderer stopped and Android System WebView could not restart."
            browserBackCallback.isEnabled = false
            return true
        }
        webView = replacement
        parent.addView(
            replacement,
            childIndex,
            layoutParams ?: LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        configureBrowser()
        statusText.text = if (didCrash) {
            "Browser renderer crashed and was restarted. Reopen the examination page."
        } else {
            "Browser renderer was stopped by Android and restarted. Reopen the examination page."
        }
        browserBackCallback.isEnabled = false
        return true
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
        } catch (_: SecurityException) {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            statusText.text = "Android did not grant access to the document picker."
        }
    }

    private fun handleDocumentPickerResult(resultCode: Int, data: Intent?) {
        // Activity recreation destroys the original WebView callback. The Android
        // Activity Result may still be delivered to the replacement Activity, but
        // there is no live page request to receive the selected URIs anymore.
        val callback = pendingFileCallback ?: run {
            statusText.text = "File selection expired because the browser was recreated. Select the attachment again."
            return
        }

        val selectedUris = if (resultCode == RESULT_OK && data != null) {
            val candidates = buildList {
                data.clipData?.let { clip ->
                    for (index in 0 until clip.itemCount) add(clip.getItemAt(index).uri)
                } ?: data.data?.let { add(it) }
            }
            candidates.filter(::isReadableExternalContentUri)
                .distinct()
                .toTypedArray()
                .takeIf { it.isNotEmpty() }
        } else null
        pendingFileCallback = null
        callback.onReceiveValue(selectedUris)
        statusText.text = if (selectedUris == null) {
            "File selection cancelled or no readable, user-granted attachment was returned."
        } else {
            "Selected " + selectedUris.size + " attachment(s)."
        }
    }

    private fun isReadableExternalContentUri(uri: Uri): Boolean {
        if (!uri.scheme.equals("content", ignoreCase = true)) return false
        val authority = uri.authority ?: return false
        if (!authority.matches(Regex("[A-Za-z0-9._-]{1,255}"))) return false
        if (authority == packageName || authority.startsWith("$packageName.")) return false
        val providerUid = packageManager.resolveContentProvider(authority, 0)?.applicationInfo?.uid
        if (providerUid == Process.myUid()) return false
        return checkUriPermission(
            uri,
            Process.myPid(),
            Process.myUid(),
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun handleQrImageSelection(uri: Uri?) {
        if (uri == null) {
            statusText.text = "QR image selection cancelled."
            return
        }
        if (!isReadableExternalContentUri(uri)) {
            statusText.text = "QR image rejected because Android did not grant safe read access."
            return
        }
        statusText.text = "Decoding QR image locally…"
        qrDecodeExecutor.submit {
            val decoded = try {
                decodeQrImage(uri)
            } catch (_: Exception) {
                null
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (decoded == null) {
                    statusText.text = "No readable QR code was found in that image."
                    return@runOnUiThread
                }
                val parsed = ExamUrlPolicy.parseInitialUrl(decoded)
                if (parsed == null) {
                    statusText.text = "QR content rejected. Only valid HTTPS exam URLs on port 443 are accepted."
                    return@runOnUiThread
                }
                val normalizedUrl = parsed.first.toString()
                if (!nativeAllowsInitialUrl(normalizedUrl, parsed.second.host)) {
                    statusText.text = "QR URL rejected because the Kotlin and Rust URL policies did not agree."
                    return@runOnUiThread
                }
                addressBar.setText(normalizedUrl)
                addressBar.setSelection(addressBar.text.length)
                statusText.text = "QR decoded locally. Review the HTTPS address, then press Open."
            }
        }
    }

    private fun decodeQrImage(uri: Uri): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > 2048) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        try {
            val width = bitmap.width
            val height = bitmap.height
            if (width <= 0 || height <= 0 || width.toLong() * height.toLong() > 4_194_304L) {
                return null
            }
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            return QrCodeDecoder.decodePixels(width, height, pixels)
        } finally {
            bitmap.recycle()
        }
    }

    private fun isPageStateRestoreAvailable(): Boolean =
        ::webView.isInitialized && WebViewFeature.isFeatureSupported(WebViewFeature.SAVE_STATE)

    private fun showMoreToolsDialog() {
        val pageStateLabel = when {
            !isPageStateRestoreAvailable() -> "Unavailable"
            preservePageStateEnabled -> "On"
            else -> "Off"
        }
        val items = arrayOf(
            "Screen capture protection: " + if (screenCaptureProtectionEnabled) "On" else "Off",
            "Page-state restoration: $pageStateLabel",
            "Import QR image",
            "Manage allowed hosts",
            "Clear website data",
            "Device and WebView diagnostics"
        )
        AlertDialog.Builder(this)
            .setTitle("More tools")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showCaptureProtectionDialog()
                    1 -> showPageStateDialog()
                    2 -> qrImagePickerLauncher.launch("image/*")
                    3 -> editAllowedHosts()
                    4 -> confirmClearWebsiteData()
                    5 -> showDiagnosticsDialog()
                }
            }
            .show()
    }

    private fun buildDiagnosticsSummary(): String {
        val appInfo = try {
            packageManager.getPackageInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        val webViewInfo = try {
            WebView.getCurrentWebViewPackage()
        } catch (_: RuntimeException) {
            null
        }
        val safeBrowsingEnabled = try {
            ::webView.isInitialized && webView.settings.safeBrowsingEnabled
        } catch (_: RuntimeException) {
            false
        }
        val nativePolicy = if (NativeExamUrlPolicy.isAvailable()) {
            "Rust JNI library loaded"
        } else {
            "Kotlin fallback (Rust JNI library unavailable)"
        }
        val webViewProvider = webViewInfo?.let {
            "${it.packageName} ${it.versionName ?: "version unknown"}"
        } ?: "Unavailable"

        return buildString {
            appendLine("ExambroDX: ${appInfo?.versionName ?: "version unknown"} (${appInfo?.longVersionCode ?: 0})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Supported ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("WebView provider: $webViewProvider")
            appendLine("URL policy: $nativePolicy")
            appendLine("Safe Browsing enabled: $safeBrowsingEnabled")
            appendLine("Bounded WebView state support: ${isPageStateRestoreAvailable()}")
            appendLine("WebView file/content URL access: disabled")
            appendLine("TLS: cancel errors surfaced by WebView; no independent X.509 validator")
            append("No serial numbers, account identifiers, URLs, allowed hosts, or exam content are included.")
        }
    }

    private fun showDiagnosticsDialog() {
        val details = buildDiagnosticsSummary()
        AlertDialog.Builder(this)
            .setTitle("Device and WebView diagnostics")
            .setMessage(details)
            .setNegativeButton("Close", null)
            .setNeutralButton("Copy details") { _, _ ->
                getSystemService(ClipboardManager::class.java).setPrimaryClip(
                    ClipData.newPlainText("ExambroDX diagnostics", details)
                )
                statusText.text = "Diagnostic details copied. Review them before sharing."
            }
            .show()
    }

    private fun showPageStateDialog() {
        val nextEnabled = !preservePageStateEnabled
        if (nextEnabled && !isPageStateRestoreAvailable()) {
            statusText.text = "This Android System WebView provider does not support bounded page-state restoration. URL-only restoration remains available."
            return
        }
        val title = if (nextEnabled) "Enable page-state restoration?" else "Disable page-state restoration?"
        val explanation = if (nextEnabled) {
            "Android WebView may temporarily serialize page state, including form inputs and URL query/fragment data, into the Android saved-instance-state bundle (maximum 256 KiB) so it can be restored after Activity recreation."
        } else {
            "Only the current HTTPS URL and local allowlist will be saved. The page will reload after Activity recreation, and unsaved form inputs may be lost."
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(
                "$explanation This data remains in Android's local lifecycle restoration flow and is not sent to an ExambroDX service. " +
                    "Leave this off if you do not want exam answers, credentials, or URL tokens included in temporary page state."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton(if (nextEnabled) "Enable" else "Disable") { _, _ ->
                preservePageStateEnabled = nextEnabled
                getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putBoolean(PRESERVE_PAGE_STATE_KEY, nextEnabled)
                    .apply()
                statusText.text = if (nextEnabled) {
                    "Bounded page-state restoration enabled."
                } else {
                    "Page-state restoration disabled. Only the current URL will be restored."
                }
            }
            .show()
    }

    private fun showCaptureProtectionDialog() {
        val nextEnabled = !screenCaptureProtectionEnabled
        val title = if (nextEnabled) "Enable screen capture protection?" else "Disable screen capture protection?"
        val explanation = if (nextEnabled) {
            "Android will block ordinary screenshots and non-secure display capture while ExambroDX is visible. Some screen sharing and casting may stop working."
        } else {
            "Android screenshot and non-secure display capture will no longer be blocked by ExambroDX."
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(
                "$explanation This is a best-effort platform control, not an anti-cheat guarantee. " +
                    "It cannot prevent an external camera, a compromised device, or every capture method."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton(if (nextEnabled) "Enable" else "Disable") { _, _ ->
                screenCaptureProtectionEnabled = nextEnabled
                getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putBoolean(SCREEN_CAPTURE_PROTECTION_KEY, nextEnabled)
                    .apply()
                applyScreenCaptureProtection()
                statusText.text = if (nextEnabled) {
                    "Screen capture protection enabled."
                } else {
                    "Screen capture protection disabled."
                }
            }
            .show()
    }

    private fun applyScreenCaptureProtection() {
        if (screenCaptureProtectionEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun showFocusModeDialog() {
        val manager = getSystemService(ActivityManager::class.java)
        val mode = manager.lockTaskModeState
        if (mode != ActivityManager.LOCK_TASK_MODE_NONE) {
            val modeName = if (mode == ActivityManager.LOCK_TASK_MODE_LOCKED) {
                "managed Lock Task Mode"
            } else {
                "screen pinning"
            }
            AlertDialog.Builder(this)
                .setTitle("Exit $modeName?")
                .setMessage("This asks Android to stop $modeName for ExambroDX.")
                .setNegativeButton("Keep active", null)
                .setPositiveButton("Exit focus mode") { _, _ ->
                    stopLockTask()
                    statusText.text = "Android was asked to exit $modeName."
                    updateFocusModeButton()
                }
                .show()
            return
        }

        val managedModeAvailable = getSystemService(DevicePolicyManager::class.java)
            .isLockTaskPermitted(packageName)
        val title = if (managedModeAvailable) "Start managed focus mode?" else "Start screen pinning?"
        val explanation = if (managedModeAvailable) {
            "This device's administrator has allowlisted ExambroDX for managed Lock Task Mode. Android will apply the administrator-configured restrictions."
        } else {
            "Android may ask you to confirm screen pinning. Screen pinning is user-controlled and can be exited using Android's system controls. Stronger managed Lock Task Mode requires an authorized device-owner setup that allowlists ExambroDX."
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage("$explanation This is not a guarantee that an unmanaged personal device cannot leave the app.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                try {
                    startLockTask()
                    statusText.text = if (managedModeAvailable) {
                        "Managed Lock Task Mode requested from Android."
                    } else {
                        "Screen pinning requested. Follow Android's system prompt if shown."
                    }
                } catch (_: SecurityException) {
                    statusText.text = "Android did not allow focus mode on this device."
                }
                updateFocusModeButton()
            }
            .show()
    }

    private fun updateFocusModeButton() {
        if (!::focusModeButton.isInitialized) return
        val mode = getSystemService(ActivityManager::class.java).lockTaskModeState
        when (mode) {
            ActivityManager.LOCK_TASK_MODE_LOCKED -> {
                focusModeButton.text = "Exit managed mode"
                focusModeButton.contentDescription = "Exit administrator-managed Lock Task Mode"
            }
            ActivityManager.LOCK_TASK_MODE_PINNED -> {
                focusModeButton.text = "Exit screen pinning"
                focusModeButton.contentDescription = "Exit Android screen pinning"
            }
            else -> {
                focusModeButton.text = "Focus mode"
                focusModeButton.contentDescription = "Request Android screen pinning or managed Lock Task Mode"
            }
        }
    }

    private fun toggleFullscreen() {
        val controller = window.insetsController
        if (controller == null) {
            statusText.text = "Fullscreen mode is unavailable on this device."
            return
        }
        val systemBars = WindowInsets.Type.systemBars()
        if (fullscreenEnabled) {
            controller.show(systemBars)
            fullscreenEnabled = false
            fullscreenButton.text = "Enter fullscreen"
            fullscreenButton.contentDescription = "Enter fullscreen presentation"
            statusText.text = "Fullscreen presentation exited."
        } else {
            controller.systemBarsBehavior =
                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(systemBars)
            fullscreenEnabled = true
            fullscreenButton.text = "Exit fullscreen"
            fullscreenButton.contentDescription = "Exit fullscreen presentation"
            statusText.text = "Fullscreen presentation enabled. Swipe from a screen edge to reveal system bars."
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

    private fun blockedNavigationResponse(): android.webkit.WebResourceResponse =
        android.webkit.WebResourceResponse(
            "text/plain",
            "UTF-8",
            403,
            "Forbidden",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream("Navigation blocked by ExambroDX".toByteArray(Charsets.UTF_8))
        )

    private fun nativeAllowsInitialUrl(rawUrl: String, expectedHost: String): Boolean {
        if (!NativeExamUrlPolicy.isAvailable()) return true
        return try {
            NativeExamUrlPolicy.allowsMainFrameNavigation(rawUrl, arrayOf(expectedHost))
        } catch (_: RuntimeException) {
            false
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    private fun allowsMainFrameNavigation(rawUrl: String): Boolean {
        if (!NativeExamUrlPolicy.isAvailable()) {
            return ExamUrlPolicy.allowsMainFrameNavigation(rawUrl, allowedHosts)
        }
        return try {
            NativeExamUrlPolicy.allowsMainFrameNavigation(rawUrl, allowedHosts.toTypedArray())
        } catch (_: RuntimeException) {
            // A native policy failure must fail closed rather than silently changing engines.
            false
        } catch (_: UnsatisfiedLinkError) {
            // A loaded library with a missing symbol must fail closed.
            false
        }
    }

    private fun openAddress() {
        if (!::webView.isInitialized) {
            statusText.text = "Android System WebView is unavailable."
            return
        }
        val parsed = ExamUrlPolicy.parseInitialUrl(addressBar.text.toString())
        if (parsed == null) {
            statusText.text = "Invalid address. Use a valid HTTPS URL on the default port."
            addressBar.error = "HTTPS URL required"
            return
        }
        val normalizedUrl = parsed.first.toString()
        if (!nativeAllowsInitialUrl(normalizedUrl, parsed.second.host)) {
            statusText.text = "URL parser disagreement. Use the ASCII/Punycode hostname form and try again."
            addressBar.error = "Unsupported or ambiguous URL"
            return
        }
        addressBar.error = null
        examOrigin = parsed.second
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        allowedHosts = saved.toSet() + parsed.second.host
        statusText.text = "Opening " + parsed.second.host
        webView.loadUrl(normalizedUrl)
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
                val entries = editor.text.toString()
                    .lineSequence()
                    .filter { it.isNotBlank() }
                    .toList()
                val parsedHosts = entries.mapNotNull(ExamUrlPolicy::parseAllowedHost).toSet()
                val rejectedCount = entries.size - parsedHosts.size
                getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putStringSet(ALLOWED_HOSTS_KEY, parsedHosts)
                    .apply()
                allowedHosts = parsedHosts + listOfNotNull(examOrigin?.host)
                statusText.text = if (rejectedCount == 0) {
                    "Saved " + parsedHosts.size + " exact allowed host(s)."
                } else {
                    "Saved " + parsedHosts.size + " valid host(s); rejected " + rejectedCount + " invalid entries."
                }
                if (rejectedCount > 0) {
                    Toast.makeText(
                        this,
                        rejectedCount.toString() + " invalid hostname entries were rejected.",
                        Toast.LENGTH_LONG
                    ).show()
                }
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

    private fun restoreBrowserState(savedInstanceState: Bundle?) {
        if (savedInstanceState == null || !::webView.isInitialized) return

        allowedHosts = savedInstanceState.getStringArrayList(STATE_ALLOWED_HOSTS)?.toSet().orEmpty()
        val savedHost = savedInstanceState.getString(STATE_EXAM_HOST)
        examOrigin = savedHost?.let {
            ExamOrigin(it, savedInstanceState.getInt(STATE_EXAM_PORT, 443))
        }
        addressBar.setText(savedInstanceState.getString(STATE_ADDRESS_TEXT).orEmpty())

        val shouldRestorePageState =
            savedInstanceState.getBoolean(STATE_PAGE_STATE_ENABLED, false) && preservePageStateEnabled
        val restored = try {
            if (
                shouldRestorePageState &&
                WebViewFeature.isFeatureSupported(WebViewFeature.SAVE_STATE)
            ) {
                webView.restoreState(savedInstanceState)
            } else {
                null
            }
        } catch (_: RuntimeException) {
            null
        }

        if (restored != null) {
            addressBar.setText(webView.url.orEmpty())
            browserBackCallback.isEnabled = webView.canGoBack()
            statusText.text = "Previous examination page restored."
            return
        }

        if (savedInstanceState.getBoolean(STATE_URL_OMITTED, false)) {
            statusText.text = "Previous URL was not saved because it contained query or fragment data. Re-enter it to continue."
            return
        }

        val savedUrl = savedInstanceState.getString(STATE_CURRENT_URL)
        val parsed = savedUrl?.let(ExamUrlPolicy::parseInitialUrl)
        if (
            parsed != null &&
            parsed.second.host in allowedHosts &&
            nativeAllowsInitialUrl(parsed.first.toString(), parsed.second.host)
        ) {
            statusText.text = "Restoring the previous exam page. Review any unsaved form entries."
            webView.loadUrl(parsed.first.toString())
        } else {
            statusText.text = "Previous exam page could not be restored safely. Re-enter the HTTPS address."
        }
    }

    private fun isUrlSafeForLifecycleStorage(rawUrl: String?): Boolean {
        val parsed = rawUrl?.let(ExamUrlPolicy::parseInitialUrl) ?: return false
        return parsed.first.rawQuery == null && parsed.first.rawFragment == null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) {
            val currentUrl = webView.url
            val safeCurrentUrl = currentUrl?.takeIf(::isUrlSafeForLifecycleStorage)
            outState.putString(STATE_CURRENT_URL, safeCurrentUrl)
            outState.putBoolean(
                STATE_URL_OMITTED,
                currentUrl != null && safeCurrentUrl == null
            )
            outState.putStringArrayList(STATE_ALLOWED_HOSTS, ArrayList(allowedHosts))
            outState.putString(STATE_EXAM_HOST, examOrigin?.host)
            outState.putInt(STATE_EXAM_PORT, examOrigin?.port ?: 443)
            val addressText = addressBar.text.toString()
            outState.putString(
                STATE_ADDRESS_TEXT,
                addressText.takeIf(::isUrlSafeForLifecycleStorage).orEmpty()
            )
            outState.putBoolean(STATE_PAGE_STATE_ENABLED, preservePageStateEnabled)

            if (preservePageStateEnabled && WebViewFeature.isFeatureSupported(WebViewFeature.SAVE_STATE)) {
                try {
                    WebViewCompat.saveState(
                        webView,
                        outState,
                        WEBVIEW_STATE_MAX_BYTES,
                        true
                    )
                } catch (_: RuntimeException) {
                    // The saved current URL remains available for a policy-checked reload.
                }
            }
        }
        super.onSaveInstanceState(outState)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window.decorView.requestLayout()
    }

    override fun onPause() {
        if (::webView.isInitialized) webView.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) webView.onResume()
        updateFocusModeButton()
    }

    override fun onDestroy() {
        if (customView != null) exitWebFullscreen()
        qrDecodeExecutor.shutdownNow()
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.webChromeClient = null
            webView.setDownloadListener(null)
            webView.webViewClient = WebViewClient()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val PREFERENCES = "exambrodx_local_preferences"
        private const val ALLOWED_HOSTS_KEY = "allowed_exact_https_hosts"
        private const val SCREEN_CAPTURE_PROTECTION_KEY = "screen_capture_protection_enabled"
        private const val PRESERVE_PAGE_STATE_KEY = "preserve_webview_page_state"
        private const val STATE_CURRENT_URL = "saved_webview_current_url"
        private const val STATE_URL_OMITTED = "saved_webview_url_omitted"
        private const val STATE_ALLOWED_HOSTS = "saved_allowed_hosts"
        private const val STATE_EXAM_HOST = "saved_exam_host"
        private const val STATE_EXAM_PORT = "saved_exam_port"
        private const val STATE_ADDRESS_TEXT = "saved_address_text"
        private const val STATE_PAGE_STATE_ENABLED = "saved_page_state_enabled"
        private const val WEBVIEW_STATE_MAX_BYTES = 256 * 1024
    }
}
