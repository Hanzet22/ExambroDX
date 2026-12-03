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
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayOutputStream
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import org.exambrodx.security.EdxPackageCodec
import org.exambrodx.security.EdxExamDocument
import org.exambrodx.security.EdxOption
import org.exambrodx.security.EdxQuestion
import org.exambrodx.security.EdxQuestionType
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.OnBackPressedCallback
import org.exambrodx.platform.WebViewSettingsAdapter
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy
import org.exambrodx.security.NativeExamUrlPolicy

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private var addressValue by androidx.compose.runtime.mutableStateOf("")
    private var statusValue by androidx.compose.runtime.mutableStateOf("Ready. Enter an HTTPS examination URL.")
    private var progressValue by androidx.compose.runtime.mutableStateOf(0)
    private var canGoBackValue by androidx.compose.runtime.mutableStateOf(false)
    private var canGoForwardValue by androidx.compose.runtime.mutableStateOf(false)
    private var isLoadingValue by androidx.compose.runtime.mutableStateOf(false)
    private var selectedTabValue by androidx.compose.runtime.mutableStateOf(ExamTab.Home)
    private var appearanceProfileValue by androidx.compose.runtime.mutableStateOf(AppearanceProfile.FOLLOW_APP_DEFAULT)
    private var appLanguageValue by androidx.compose.runtime.mutableStateOf(AppLanguage.EN_US.tag)
    private var userAgentValue by androidx.compose.runtime.mutableStateOf("")
    private var importedFileNameValue by androidx.compose.runtime.mutableStateOf("No file selected")
    private var importedExamTitleValue by androidx.compose.runtime.mutableStateOf("No .edx package imported")
    private var importedExam: EdxExamDocument? = null
    private var pendingEdxExam: EdxExamDocument? = null
    private var pendingEdxBytes: ByteArray? = null
    private val createEdxDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.exambrodx.edx")
    ) { uri ->
        val bytes = pendingEdxBytes
        pendingEdxBytes = null
        if (uri == null || bytes == null) {
            bytes?.fill(0)
            pendingEdxExam = null
            statusValue = "EDX package creation cancelled."
        } else {
            runCatching {
                contentResolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                    ?: error("Unable to open destination.")
            }.onSuccess {
                importedFileNameValue = uri.lastPathSegment ?: "Created .edx package"
                importedExam = pendingEdxExam
                importedExamTitleValue = pendingEdxExam?.let { "${it.title} · ${it.questions.size} questions" }
                    ?: "Package saved"
                statusValue = "Encrypted .edx package created successfully."
            }.onFailure {
                statusValue = "Could not save .edx package: ${it.message ?: "storage error"}"
            }
            bytes.fill(0)
            pendingEdxExam = null
        }
    }
    private var defaultUserAgent: String = ""
    private val webFileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val selectedUris = if (result.resultCode == RESULT_OK && data != null) {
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
    private val importExamDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            statusValue = ".edx import cancelled."
        } else {
            importedExam = null
            importedExamTitleValue = "No package unlocked"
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
        appearanceProfileValue = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getString(APPEARANCE_PROFILE_KEY, AppearanceProfile.FOLLOW_APP_DEFAULT.name)
            ?.let { stored -> runCatching { AppearanceProfile.valueOf(stored) }.getOrNull() }
            ?: AppearanceProfile.FOLLOW_APP_DEFAULT
        appLanguageValue = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getString(APP_LANGUAGE_KEY, AppLanguage.EN_US.tag)?.let { AppLanguage.fromTag(it).tag } ?: AppLanguage.EN_US.tag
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
        savedInstanceState?.getString(SELECTED_TAB_KEY)?.let { savedTab ->
            selectedTabValue = runCatching { ExamTab.valueOf(savedTab) }.getOrDefault(ExamTab.Home)
        }
        savedInstanceState?.getBundle(WEBVIEW_STATE_KEY)?.let { state ->
            if (webView.restoreState(state) != null) {
                addressValue = webView.url.orEmpty()
                canGoBackValue = webView.canGoBack()
                canGoForwardValue = webView.canGoForward()
                browserBackCallback.isEnabled = canGoBackValue
                statusValue = "Previous browser session restored."
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) {
            val browserState = Bundle()
            webView.saveState(browserState)
            outState.putBundle(WEBVIEW_STATE_KEY, browserState)
        }
        outState.putString(SELECTED_TAB_KEY, selectedTabValue.name)
        super.onSaveInstanceState(outState)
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
                onImportFile = { importExamDocument.launch(arrayOf("*/*")) },
                onScanQr = { scanExamQr() },
                onCreateEdx = { promptCreateEdx() },
                importedExamTitle = importedExamTitleValue,
                importedQuestionCount = importedExam?.questions?.size ?: 0,
                onStartExam = { startImportedExam() },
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
                showFlutterTools = BuildConfig.FLUTTER_TOOLS_ENABLED,
                onOpenFlutterTools = {
                    if (BuildConfig.FLUTTER_TOOLS_ENABLED) {
                        startActivity(Intent().setClassName(this, "org.exambrodx.FlutterToolsActivity"))
                    } else {
                        statusValue = "Flutter diagnostics are excluded from the lightweight debug build."
                    }
                },
                appearanceProfile = appearanceProfileValue,
                onAppearanceProfileChange = { profile ->
                    appearanceProfileValue = profile
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                        .putString(APPEARANCE_PROFILE_KEY, profile.name)
                        .apply()
                },
                language = appLanguageValue,
                onLanguageChange = { language ->
                    appLanguageValue = AppLanguage.fromTag(language).tag
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                        .putString(APP_LANGUAGE_KEY, appLanguageValue)
                        .apply()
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
                if (NativeExamUrlPolicy.allowsMainFrameNavigation(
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
            webFileChooserLauncher.launch(
                Intent.createChooser(picker, "Choose exam attachment")
            )
        } catch (_: ActivityNotFoundException) {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            statusValue = "No compatible document picker is available."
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
        val instructions = EditText(this).apply {
            hint = "Exam instructions (optional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }
        val durationMinutes = EditText(this).apply {
            hint = "Time limit in minutes (optional, 1–1440)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val password = EditText(this).apply {
            hint = "Package password (12+ characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val confirmPassword = EditText(this).apply {
            hint = "Confirm package password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val questions = mutableListOf<EdxQuestion>()
        val addQuestionButton = Button(this).apply {
            text = "Add question (required)"
            setOnClickListener {
                promptQuestionEditor { question ->
                    questions.add(question)
                    text = "Questions added: ${questions.size}"
                }
            }
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(title, matchWrap())
            addView(description, matchWrap())
            addView(instructions, matchWrap())
            addView(durationMinutes, matchWrap())
            addView(addQuestionButton, matchWrap())
            addView(password, matchWrap())
            addView(confirmPassword, matchWrap())
        }
        AlertDialog.Builder(this)
            .setTitle("Create encrypted .edx")
            .setMessage("Add one or more questions. Single-choice, multiple-choice, true/false, and short-answer types are supported. AES-256-GCM protects the complete package. The password is never saved.")
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton("Cancel") { _, _ ->
                password.text.clear()
                confirmPassword.text.clear()
            }
            .setOnCancelListener {
                password.text.clear()
                confirmPassword.text.clear()
            }
            .setPositiveButton("Create") { _, _ ->
                val passwordChars = password.text.toString().toCharArray()
                val confirmationChars = confirmPassword.text.toString().toCharArray()
                password.text.clear()
                confirmPassword.text.clear()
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
                val durationText = durationMinutes.text.toString().trim()
                val durationSeconds = if (durationText.isBlank()) {
                    null
                } else {
                    durationText.toIntOrNull()?.takeIf { it in 1..1_440 }?.times(60)
                }
                if (durationText.isNotBlank() && durationSeconds == null) {
                    statusValue = "Time limit must be a whole number from 1 to 1,440 minutes."
                    passwordChars.fill('\u0000')
                    return@setPositiveButton
                }
                val exam = EdxExamDocument(
                    title = title.text.toString().trim(),
                    description = description.text.toString().trim(),
                    instructions = instructions.text.toString().trim(),
                    durationSeconds = durationSeconds,
                    questions = questions.toList()
                )
                val validation = runCatching { exam.validate(allowDraft = false) }
                if (validation.isFailure) {
                    statusValue = validation.exceptionOrNull()?.message ?: "Add a valid question before creating the package."
                    passwordChars.fill('\u0000')
                    return@setPositiveButton
                }
                statusValue = "Building encrypted .edx package…"
                Thread {
                    val result = runCatching { EdxPackageCodec.create(exam, passwordChars) }
                    passwordChars.fill('\u0000')
                    runOnUiThread {
                        result.onSuccess { bytes ->
                            pendingEdxBytes?.fill(0)
                            pendingEdxBytes = bytes
                            pendingEdxExam = exam
                            val safeName = exam.title.replace(Regex("[^A-Za-z0-9._-]+"), "_")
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

    private fun promptQuestionEditor(onSave: (EdxQuestion) -> Unit) {
        val types = arrayOf(
            "Single choice",
            "Multiple choice",
            "True / False",
            "Short answer"
        )
        val questionTypes = arrayOf(
            EdxQuestionType.SINGLE_CHOICE,
            EdxQuestionType.MULTIPLE_CHOICE,
            EdxQuestionType.TRUE_FALSE,
            EdxQuestionType.SHORT_ANSWER
        )
        AlertDialog.Builder(this)
            .setTitle("Choose question type")
            .setItems(types) { _, selected ->
                showQuestionEditor(questionTypes[selected], onSave)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showQuestionEditor(type: EdxQuestionType, onSave: (EdxQuestion) -> Unit) {
        val prompt = EditText(this).apply {
            hint = "Question prompt"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
        }
        val options = EditText(this).apply {
            hint = "One option per line (2–10)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            setText("Option A\nOption B")
        }
        val points = EditText(this).apply {
            hint = "Points (1–100)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("1")
        }
        val required = CheckBox(this).apply {
            text = "Required question"
            isChecked = true
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(prompt, matchWrap())
            if (type == EdxQuestionType.SINGLE_CHOICE || type == EdxQuestionType.MULTIPLE_CHOICE) {
                addView(options, matchWrap())
            }
            addView(points, matchWrap())
            addView(required, matchWrap())
        }
        val title = when (type) {
            EdxQuestionType.SINGLE_CHOICE -> "Add single-choice question"
            EdxQuestionType.MULTIPLE_CHOICE -> "Add multiple-choice question"
            EdxQuestionType.TRUE_FALSE -> "Add true / false question"
            EdxQuestionType.SHORT_ANSWER -> "Add short-answer question"
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                val optionTexts = when (type) {
                    EdxQuestionType.SHORT_ANSWER -> emptyList()
                    EdxQuestionType.TRUE_FALSE -> listOf("True", "False")
                    else -> options.text.toString().lineSequence()
                        .map(String::trim).filter(String::isNotBlank).toList()
                }
                val validOptionCount = when (type) {
                    EdxQuestionType.SHORT_ANSWER -> optionTexts.isEmpty()
                    EdxQuestionType.TRUE_FALSE -> optionTexts.size == 2
                    else -> optionTexts.size in 2..10
                }
                if (prompt.text.isNullOrBlank() || !validOptionCount) {
                    statusValue = if (type == EdxQuestionType.SHORT_ANSWER) {
                        "A short-answer question needs a prompt."
                    } else {
                        "A choice question needs a prompt and 2–10 non-empty options."
                    }
                    return@setPositiveButton
                }
                val pointValue = points.text.toString().toIntOrNull()?.takeIf { it in 1..100 }
                if (pointValue == null) {
                    statusValue = "Question points must be a whole number from 1 to 100."
                    return@setPositiveButton
                }
                onSave(
                    EdxQuestion(
                        id = "q_${java.util.UUID.randomUUID().toString().replace("-", "")}",
                        prompt = prompt.text.toString().trim(),
                        type = type,
                        required = required.isChecked,
                        points = pointValue,
                        options = optionTexts.mapIndexed { index, text ->
                            EdxOption(
                                id = if (type == EdxQuestionType.TRUE_FALSE) {
                                    if (index == 0) "true" else "false"
                                } else "o${index + 1}",
                                text = text
                            )
                        }
                    )
                )
            }
            .show()
    }

    private fun startImportedExam() {
        val exam = importedExam
        if (exam == null) {
            statusValue = "Import or create an .edx package first."
            return
        }
        val validation = runCatching { exam.validate(allowDraft = false) }
        if (validation.isFailure) {
            statusValue = validation.exceptionOrNull()?.message ?: "This package has no startable questions."
            return
        }
        startActivity(
            Intent(this, ExamSessionActivity::class.java)
                .putExtra(ExamSessionActivity.EXTRA_EXAM_JSON, exam.toJson())
        )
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
            .setNegativeButton("Cancel") { _, _ -> password.text.clear() }
            .setOnCancelListener { password.text.clear() }
            .setPositiveButton("Unlock") { _, _ ->
                val passwordChars = password.text.toString().toCharArray()
                password.text.clear()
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
                            importedExam = info.exam
                            importedExamTitleValue = "${info.title} · ${info.exam.questions.size} questions"
                            statusValue = "EDX package authenticated. ${info.exam.questions.size} questions are ready."
                        }.onFailure {
                            importedExam = null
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
        try {
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MAX_EDX_PACKAGE_BYTES) {
                    ".edx file exceeds the 64 MiB limit."
                }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        } finally {
            buffer.fill(0)
            output.reset()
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

    private fun scanExamQr() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        statusValue = if (AppLanguage.fromTag(appLanguageValue).isIndonesian || AppLanguage.fromTag(appLanguageValue).isMalay) "Membuka pemindai QR..." else "Opening QR scanner..."
        GmsBarcodeScanning.getClient(this, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val scannedValue = barcode.rawValue?.trim()
                if (scannedValue.isNullOrEmpty()) {
                    statusValue = if (appLanguageValue == "id") {
                        "Kode QR tidak berisi teks yang dapat dibaca."
                    } else {
                        "The QR code did not contain readable text."
                    }
                } else {
                    addressValue = scannedValue
                    openAddress(scannedValue)
                }
            }
            .addOnCanceledListener {
                statusValue = if (appLanguageValue == "id") "Pemindaian QR dibatalkan." else "QR scan cancelled."
            }
            .addOnFailureListener {
                statusValue = if (appLanguageValue == "id") {
                    "Pemindai QR tidak tersedia. Periksa Google Play services atau masukkan tautan HTTPS secara manual."
                } else {
                    "QR scanner unavailable. Check Google Play services or enter the HTTPS link manually."
                }
            }
    }

    private fun openAddress(rawAddress: String) {
        val parsed = ExamUrlPolicy.parseInitialUrl(rawAddress)
        if (parsed == null) {
            statusValue = if (appLanguageValue == "id") "Alamat tidak valid. Gunakan URL HTTPS pada port standar." else "Invalid address. Use a valid HTTPS URL on the default port."
            return
        }
        examOrigin = parsed.second
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        allowedHosts = saved.toSet() + parsed.second.host
        statusValue = if (appLanguageValue == "id") "Membuka " + parsed.second.host else "Opening " + parsed.second.host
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
        private const val APPEARANCE_PROFILE_KEY = "appearance_profile"
        private const val APP_LANGUAGE_KEY = "app_language"
        private const val ALLOWED_HOSTS_KEY = "allowed_exact_https_hosts"
        private const val EXAM_SHORTCUTS_KEY = "local_exam_shortcuts"
        private const val MAX_EDX_PACKAGE_BYTES = 64 * 1024 * 1024
        private const val WEBVIEW_STATE_KEY = "exambrodx_webview_state"
        private const val SELECTED_TAB_KEY = "exambrodx_selected_tab"
    }
}
