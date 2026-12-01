package org.exambrodx

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.database.Cursor
import android.provider.OpenableColumns
import android.net.Uri
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayOutputStream
import org.exambrodx.security.EdxPackageCodec
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.OnBackPressedCallback
import org.exambrodx.platform.WebViewSettingsAdapter
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private var addressValue by androidx.compose.runtime.mutableStateOf("")
    private var statusValue by androidx.compose.runtime.mutableStateOf("Ready. Enter an HTTPS examination URL.")
    private var progressValue by androidx.compose.runtime.mutableStateOf(0)
    private var canGoBackValue by androidx.compose.runtime.mutableStateOf(false)
    private var canGoForwardValue by androidx.compose.runtime.mutableStateOf(false)
    private var isLoadingValue by androidx.compose.runtime.mutableStateOf(false)
    private var selectedTabValue by androidx.compose.runtime.mutableStateOf(ExamTab.Home)
    private var userAgentValue by androidx.compose.runtime.mutableStateOf("")
    private var importedFileNameValue by androidx.compose.runtime.mutableStateOf("No file selected")
    private var importedExamTitleValue by androidx.compose.runtime.mutableStateOf("No .edx package imported")
    private var pendingEdxBytes: ByteArray? = null
    private val createEdxDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.exambrodx.edx")
    ) { uri ->
        val bytes = pendingEdxBytes
        pendingEdxBytes = null
        if (uri == null || bytes == null) {
            bytes?.fill(0)
            statusValue = "EDX package creation cancelled."
        } else {
            runCatching {
                contentResolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                    ?: error("Unable to open destination.")
            }.onSuccess {
                importedFileNameValue = uri.lastPathSegment ?: "Created .edx package"
                statusValue = "Encrypted .edx package created successfully."
            }.onFailure {
                statusValue = "Could not save .edx package: ${it.message ?: "storage error"}"
            }
            bytes.fill(0)
        }
    }
    private var defaultUserAgent: String = ""
    private val importExamDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            statusValue = ".edx import cancelled."
        } else {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            importedFileNameValue = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                ?: uri.lastPathSegment ?: "Selected file"
            if (!importedFileNameValue.endsWith(".edx", ignoreCase = true)) {
                statusValue = "Unsupported file. ExambroDX imports .edx packages only."
            } else {
                promptEdxPassword(uri)
            }
        }
    }
    private var examOrigin: ExamOrigin? = null
    private var allowedHosts: Set<String> = emptySet()
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var browserBackCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

    private fun buildNativeInterface() {
        webView = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            contentDescription = "Examination website"
        }
        setContent {
            ExambroBrowserScreen(
                address = addressValue,
                onAddressChange = { addressValue = it },
                status = statusValue,
                progress = progressValue,
                canGoBack = canGoBackValue,
                canGoForward = canGoForwardValue,
                isLoading = isLoadingValue,
                webView = webView,
                selectedTab = selectedTabValue,
                onTabSelected = { selectedTabValue = it },
                userAgent = userAgentValue,
                onUserAgentApply = { requested ->
                    webView.settings.userAgentString = if (requested.isBlank()) defaultUserAgent else requested
                    userAgentValue = requested
                    statusValue = if (requested.isBlank()) "System default User-Agent restored." else "Custom User-Agent applied. Reload the page to use it."
                },
                importedFileName = importedFileNameValue,
                onImportFile = { importExamDocument.launch(arrayOf("application/vnd.exambrodx.edx", "application/octet-stream")) },
                onCreateEdx = { promptCreateEdx() },
                importedExamTitle = importedExamTitleValue,
                onCreateShortcut = {
                    val candidate = addressValue.trim()
                    if (ExamUrlPolicy.parseInitialUrl(candidate) != null) {
                        val prefs = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
                        val shortcuts = prefs.getStringSet(EXAM_SHORTCUTS_KEY, emptySet()).orEmpty().toMutableSet()
                        shortcuts.add(candidate)
                        prefs.edit().putStringSet(EXAM_SHORTCUTS_KEY, shortcuts).apply()
                        statusValue = "Exam shortcut saved locally."
                    } else {
                        statusValue = "Enter a valid HTTPS exam address before saving a shortcut."
                    }
                },
                onOpen = { openAddress(addressValue) },
                onBack = { if (webView.canGoBack()) webView.goBack() },
                onForward = { if (webView.canGoForward()) webView.goForward() },
                onReload = { webView.reload() },
                onStop = {
                    webView.stopLoading()
                    isLoadingValue = false
                    statusValue = "Page loading stopped by user."
                },
                onAllowedHosts = { editAllowedHosts() },
                onClearWebsiteData = { confirmClearWebsiteData() },
                onOpenFlutterTools = {
                    startActivity(Intent(this, FlutterToolsActivity::class.java))
                }
            )
        }
    }

    private fun configureBrowser() {
        WebViewSettingsAdapter.configure(webView)
        defaultUserAgent = webView.settings.userAgentString.orEmpty()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                if (!request.isForMainFrame) return false
                if (ExamUrlPolicy.allowsMainFrameNavigation(
                        request.url.toString(), allowedHosts
                    )) return false
                statusValue = "Blocked host or insecure top-level navigation."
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
                statusValue = "Secure connection failed. Navigation was cancelled."
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                isLoadingValue = true
                statusValue = "Loading examination page…"
                canGoBackValue = view.canGoBack()
                canGoForwardValue = view.canGoForward()
            }

            override fun onPageFinished(view: WebView, url: String) {
                isLoadingValue = false
                statusValue = "Page loaded. Exam website is hosted externally."
                canGoBackValue = view.canGoBack()
                canGoForwardValue = view.canGoForward()
                browserBackCallback.isEnabled = view.canGoBack()
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                canGoBackValue = view.canGoBack()
                canGoForwardValue = view.canGoForward()
                browserBackCallback.isEnabled = view.canGoBack()
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
                statusValue = "Unsafe destination blocked by Safe Browsing."
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressValue = newProgress
                isLoadingValue = newProgress < 100
                canGoBackValue = view.canGoBack()
                canGoForwardValue = view.canGoForward()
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
            statusValue = "No compatible document picker is available."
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
        statusValue = if (selectedUris == null) {
            "File selection cancelled."
        } else {
            "Selected " + selectedUris.size + " attachment(s)."
        }
    }

    private fun promptCreateEdx() {
        val title = EditText(this).apply {
            hint = "Exam title"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val description = EditText(this).apply {
            hint = "Description (optional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }
        val password = EditText(this).apply {
            hint = "Package password (12+ characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val confirmPassword = EditText(this).apply {
            hint = "Confirm package password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(title, matchWrap())
            addView(description, matchWrap())
            addView(password, matchWrap())
            addView(confirmPassword, matchWrap())
        }
        AlertDialog.Builder(this)
            .setTitle("Create encrypted .edx")
            .setMessage("Creates a version 1 package with an AES-256-GCM encrypted manifest. Keep the password safe; ExambroDX does not store it.")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                val titleValue = title.text.toString()
                val descriptionValue = description.text.toString()
                val passwordChars = password.text.toString().toCharArray()
                val confirmationChars = confirmPassword.text.toString().toCharArray()
                if (!passwordChars.contentEquals(confirmationChars)) {
                    statusValue = "Password confirmation does not match."
                    passwordChars.fill('\u0000')
                    confirmationChars.fill('\u0000')
                    return@setPositiveButton
                }
                confirmationChars.fill('\u0000')
                if (passwordChars.size < 12) {
                    statusValue = "Use a package password with at least 12 characters."
                    passwordChars.fill('\u0000')
                    return@setPositiveButton
                }
                statusValue = "Building encrypted .edx package…"
                Thread {
                    val result = runCatching {
                        EdxPackageCodec.create(titleValue, descriptionValue, passwordChars)
                    }
                    passwordChars.fill('\u0000')
                    runOnUiThread {
                        result.onSuccess { bytes ->
                            pendingEdxBytes?.fill(0)
                            pendingEdxBytes = bytes
                            val safeName = titleValue.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_")
                                .trim('_').take(64).ifBlank { "exam" }
                            createEdxDocument.launch("$safeName.edx")
                        }.onFailure {
                            statusValue = "EDX creation failed: ${it.message ?: "invalid package data"}"
                        }
                    }
                }.start()
            }
            .show()
    }

    private fun promptEdxPassword(uri: Uri) {
        val password = EditText(this).apply {
            hint = "Package password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Unlock .edx package")
            .setMessage("The password is used locally to authenticate and decrypt this package. It is not saved.")
            .setView(password)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Unlock") { _, _ ->
                val passwordChars = password.text.toString().toCharArray()
                statusValue = "Authenticating and validating .edx package…"
                Thread {
                    val result = runCatching {
                        val bytes = contentResolver.openInputStream(uri)?.use { readEdxBytes(it) }
                            ?: error("Unable to read selected file.")
                        try { EdxPackageCodec.inspect(bytes, passwordChars) }
                        finally { bytes.fill(0) }
                    }
                    passwordChars.fill('\u0000')
                    runOnUiThread {
                        result.onSuccess { info ->
                            importedExamTitleValue = info.title
                            statusValue = "EDX package authenticated. Manifest validated: ${info.title}"
                        }.onFailure {
                            importedExamTitleValue = "Package not unlocked"
                            statusValue = "EDX import rejected: ${it.message ?: "invalid package"}"
                        }
                    }
                }.start()
            }
            .show()
    }

    private fun readEdxBytes(input: java.io.InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= 64 * 1024 * 1024) { ".edx file exceeds the 64 MiB limit." }
            output.write(buffer, 0, count)
        }
        buffer.fill(0)
        return output.toByteArray()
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
        isLoadingValue = false
        webView.clearCache(true)
        webView.clearHistory()
        webView.clearFormData()
        webView.clearSslPreferences()
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
            runOnUiThread {
                statusValue = "Website data cleared. Allowed hosts were kept."
                Toast.makeText(this, "Website data cleared.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openAddress(rawAddress: String) {
        val parsed = ExamUrlPolicy.parseInitialUrl(rawAddress)
        if (parsed == null) {
            statusValue = "Invalid address. Use a valid HTTPS URL on the default port."
            return
        }
        examOrigin = parsed.second
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        allowedHosts = saved.toSet() + parsed.second.host
        statusValue = "Opening " + parsed.second.host
        progressValue = 0
        isLoadingValue = true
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
                statusValue = "Saved " + parsedHosts.size + " exact allowed host(s)."
            }
            .show()
    }

    private fun styledButton(
        label: String,
        primary: Boolean = false,
        action: () -> Unit
    ): Button = Button(this).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(8), 0, dp(8), 0)
        contentDescription = label
        setTextColor(if (primary) Color.WHITE else getColor(R.color.exambrodx_ink))
        background = roundedBackground(
            if (primary) "#2457C5" else "#FFFFFF",
            if (primary) "#2457C5" else "#D7DEEA",
            10
        )
        setOnClickListener { action() }
    }

    private fun roundedBackground(fill: String, stroke: String, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor(fill))
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), Color.parseColor(stroke))
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun weightedButton() = LinearLayout.LayoutParams(
        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onPause() {
        if (::webView.isInitialized) {
            ExamBridgeSnapshot.update(statusValue, webView.url, allowedHosts.size)
        }
        super.onPause()
    }

    override fun onDestroy() {
        pendingEdxBytes?.fill(0)
        pendingEdxBytes = null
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
        private const val EXAM_SHORTCUTS_KEY = "local_exam_shortcuts"
        private const val FILE_CHOOSER_REQUEST = 4102
    }
}
