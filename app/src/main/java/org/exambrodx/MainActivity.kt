package org.exambrodx

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.database.Cursor
import android.provider.OpenableColumns
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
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
import org.exambrodx.network.SystemDnsStatus
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy
import org.exambrodx.security.NativeExamUrlPolicy
import org.exambrodx.browser.BrowserEngine
import org.exambrodx.browser.BrowserEngineFactory
import org.exambrodx.browser.FileChooserRequest
import org.exambrodx.browser.NavigationDecision
import org.exambrodx.browser.NavigationRequest
import org.exambrodx.platform.AppPinning
import org.exambrodx.platform.ObscuredTouchPolicy

class MainActivity : ComponentActivity() {
    private lateinit var browserEngine: BrowserEngine
    private val qrImageDecodeExecutor = Executors.newSingleThreadExecutor()
    private fun ui(key: String): String = AppLanguage.fromTag(appLanguageValue).text(key)
    private var addressValue by androidx.compose.runtime.mutableStateOf("")
    private var statusValue by androidx.compose.runtime.mutableStateOf("Ready. Enter an HTTPS examination URL.")
    private var privateDnsStatusValue by androidx.compose.runtime.mutableStateOf("Private DNS status unavailable.")
    private var privateDnsCallbackRegistered = false
    private val privateDnsNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshPrivateDnsStatus()
        }

        override fun onLost(network: Network) {
            refreshPrivateDnsStatus()
        }

        override fun onLinkPropertiesChanged(
            network: Network,
            linkProperties: android.net.LinkProperties
        ) {
            runOnUiThread {
                privateDnsStatusValue = SystemDnsStatus.from(linkProperties).description
            }
        }
    }
    private var progressValue by androidx.compose.runtime.mutableStateOf(0)
    private var canGoBackValue by androidx.compose.runtime.mutableStateOf(false)
    private var canGoForwardValue by androidx.compose.runtime.mutableStateOf(false)
    private var isLoadingValue by androidx.compose.runtime.mutableStateOf(false)
    private var selectedTabValue by androidx.compose.runtime.mutableStateOf(ExamTab.Home)
    private var appearanceProfileValue by androidx.compose.runtime.mutableStateOf(AppearanceProfile.FOLLOW_APP_DEFAULT)
    private var nativeTypefaceProfileValue by androidx.compose.runtime.mutableStateOf(NativeTypefaceProfile.SYSTEM_DEFAULT)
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
        pendingFileCallback?.invoke(selectedUris?.toList())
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
    private val importQrImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        handleQrImageSelection(uri)
    }
    private var examOrigin: ExamOrigin? = null
    private var allowedHosts: Set<String> = emptySet()
    private var pendingFileCallback: ((List<Uri>?) -> Unit)? = null
    private var currentUrlValue by androidx.compose.runtime.mutableStateOf("")
    private lateinit var browserBackCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ObscuredTouchPolicy.enablePlatformFiltering(window.decorView)
        DiagnosticLogStore.info(applicationContext, "Activity", "MainActivity created")
        if (intent.getBooleanExtra(EXTRA_OPEN_DIAGNOSTIC_LOGS, false)) {
            startActivity(Intent(this, DiagnosticLogsActivity::class.java))
            finish()
            return
        }
        appearanceProfileValue = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getString(APPEARANCE_PROFILE_KEY, AppearanceProfile.FOLLOW_APP_DEFAULT.name)
            ?.let { stored -> runCatching { AppearanceProfile.valueOf(stored) }.getOrNull() }
            ?: AppearanceProfile.FOLLOW_APP_DEFAULT
        nativeTypefaceProfileValue = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getString(NATIVE_TYPEFACE_PROFILE_KEY, NativeTypefaceProfile.SYSTEM_DEFAULT.name)
            ?.let { stored -> runCatching { NativeTypefaceProfile.valueOf(stored) }.getOrNull() }
            ?: NativeTypefaceProfile.SYSTEM_DEFAULT
        appLanguageValue = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getString(APP_LANGUAGE_KEY, AppLanguage.EN_US.tag)?.let { AppLanguage.fromTag(it).tag } ?: AppLanguage.EN_US.tag
        browserEngine = BrowserEngineFactory.createProduction(this)
        userAgentValue = browserEngine.defaultUserAgent
        configureBrowser()
        refreshPrivateDnsStatus()
        browserBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (browserEngine.canGoBack) {
                    browserEngine.goBack()
                } else {
                    finish()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, browserBackCallback)
        buildNativeInterface()
        savedInstanceState?.getString(SELECTED_TAB_KEY)?.let { savedTab ->
            selectedTabValue = runCatching { ExamTab.valueOf(savedTab) }.getOrDefault(ExamTab.Home)
        }
        savedInstanceState?.getString(CURRENT_URL_KEY)?.takeIf { it.isNotBlank() }?.let { savedUrl ->
            currentUrlValue = savedUrl
            addressValue = savedUrl
            browserEngine.loadUrl(savedUrl)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(CURRENT_URL_KEY, browserEngine.currentUrl.orEmpty())
        outState.putString(SELECTED_TAB_KEY, selectedTabValue.name)
        super.onSaveInstanceState(outState)
    }

    private fun buildNativeInterface() {
        setContent {
            ExambroBrowserScreen(
                address = addressValue,
                onAddressChange = { addressValue = it },
                status = statusValue,
                privateDnsStatus = privateDnsStatusValue,
                progress = progressValue,
                canGoBack = canGoBackValue,
                canGoForward = canGoForwardValue,
                isLoading = isLoadingValue,
                browserView = browserEngine.view,
                currentUrl = currentUrlValue,
                selectedTab = selectedTabValue,
                onTabSelected = { selectedTabValue = it },
                userAgent = userAgentValue,
                onUserAgentApply = { requested ->
                    browserEngine.setUserAgentOverride(requested.ifBlank { null })
                    userAgentValue = requested.ifBlank { browserEngine.defaultUserAgent }
                    statusValue = if (requested.isBlank()) "System default User-Agent restored." else "Custom User-Agent applied. Reload the page to use it."
                },
                importedFileName = importedFileNameValue,
                onImportFile = { importExamDocument.launch(arrayOf("*/*")) },
                onScanQr = { scanExamQr() },
                onImportQrImage = { importQrImage.launch("image/*") },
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
                onBack = { if (browserEngine.canGoBack) browserEngine.goBack() },
                onForward = { if (browserEngine.canGoForward) browserEngine.goForward() },
                onReload = { browserEngine.reload() },
                onStop = {
                    browserEngine.stopLoading()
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
                onPinApp = {
                    statusValue = when (AppPinning.request(this)) {
                        AppPinning.Result.Requested -> "Android screen pinning requested. Follow the system prompt to pin or exit."
                        AppPinning.Result.Unavailable -> "Screen pinning is unavailable for this device or profile."
                    }
                },
                onOpenDiagnosticLogs = {
                    startActivity(Intent(this, DiagnosticLogsActivity::class.java))
                },
                appearanceProfile = appearanceProfileValue,
                onAppearanceProfileChange = { profile ->
                    appearanceProfileValue = profile
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                        .putString(APPEARANCE_PROFILE_KEY, profile.name)
                        .apply()
                },
                nativeTypefaceProfile = nativeTypefaceProfileValue,
                onNativeTypefaceProfileChange = { profile ->
                    nativeTypefaceProfileValue = profile
                    getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                        .putString(NATIVE_TYPEFACE_PROFILE_KEY, profile.name)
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
        browserEngine.setClient(object : BrowserEngine.Client {
            override fun onNavigationRequest(request: NavigationRequest): NavigationDecision {
                if (!request.isMainFrame) return NavigationDecision.ALLOW
                if (NativeExamUrlPolicy.allowsMainFrameNavigation(
                        request.uri.toString(), allowedHosts
                    )) return NavigationDecision.ALLOW
                statusValue = "Blocked host or insecure top-level navigation."
                Toast.makeText(
                    this@MainActivity,
                    "Host not allowlisted. Review Allowed hosts to add an exact hostname.",
                    Toast.LENGTH_LONG
                ).show()
                return NavigationDecision.BLOCK
            }

            override fun onPageStarted(url: String) {
                currentUrlValue = url
                addressValue = url
                DiagnosticLogStore.info(applicationContext, "Browser", "Navigation started for host " + (Uri.parse(url).host ?: "unknown"))
                isLoadingValue = true
                progressValue = 0
                statusValue = "Loading examination page…"
                canGoBackValue = browserEngine.canGoBack
                canGoForwardValue = browserEngine.canGoForward
                browserBackCallback.isEnabled = browserEngine.canGoBack
            }

            override fun onProgressChanged(progress: Int) {
                progressValue = progress.coerceIn(0, 100)
                isLoadingValue = progressValue < 100
                canGoBackValue = browserEngine.canGoBack
                canGoForwardValue = browserEngine.canGoForward
                browserBackCallback.isEnabled = browserEngine.canGoBack
            }

            override fun onPageFinished(url: String) {
                currentUrlValue = url
                addressValue = url
                DiagnosticLogStore.info(applicationContext, "Browser", "Navigation finished for host " + (Uri.parse(url).host ?: "unknown"))
                isLoadingValue = false
                progressValue = 100
                statusValue = "Page loaded. Exam website is hosted externally."
                canGoBackValue = browserEngine.canGoBack
                canGoForwardValue = browserEngine.canGoForward
                browserBackCallback.isEnabled = browserEngine.canGoBack
            }

            override fun onLoadError(url: String, code: Int, description: String) {
                isLoadingValue = false
                DiagnosticLogStore.warn(applicationContext, "Browser", "Load failed for host " + (Uri.parse(url).host ?: "unknown") + " with code $code")
                statusValue = "Page load failed ($code): $description"
            }

            override fun onHttpError(url: String, statusCode: Int) {
                if (statusCode >= 400) statusValue = "The exam site returned HTTP $statusCode."
            }

            override fun onTlsError(url: String) {
                isLoadingValue = false
                DiagnosticLogStore.warn(applicationContext, "TLS", "Secure connection failed for host " + (Uri.parse(url).host ?: "unknown"))
                statusValue = "Secure connection failed. Navigation was cancelled."
            }

            override fun onUnsafeResource(url: String) {
                isLoadingValue = false
                DiagnosticLogStore.warn(applicationContext, "SafeBrowsing", "Unsafe destination blocked for host " + (Uri.parse(url).host ?: "unknown"))
                statusValue = "Unsafe destination blocked by Safe Browsing."
            }

            override fun onFileChooser(
                request: FileChooserRequest,
                callback: (List<Uri>?) -> Unit
            ) {
                pendingFileCallback = callback
                launchDocumentPicker(request)
            }
        })
    }

    private fun launchDocumentPicker(request: FileChooserRequest) {
        val acceptedTypes = request.acceptedMimeTypes.toTypedArray()
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = if (acceptedTypes.size == 1) acceptedTypes[0] else "*/*"
            if (acceptedTypes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, acceptedTypes)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, request.allowMultiple)
        }
        try {
            webFileChooserLauncher.launch(
                Intent.createChooser(picker, "Choose exam attachment")
            )
        } catch (_: ActivityNotFoundException) {
            pendingFileCallback?.invoke(null)
            pendingFileCallback = null
            statusValue = "No compatible document picker is available."
        }
    }

    private fun promptCreateEdx() {
        val title = EditText(this).apply {
            hint = ui("native.exam_title")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val description = EditText(this).apply {
            hint = ui("native.description_optional")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }
        val instructions = EditText(this).apply {
            hint = ui("native.instructions_optional")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }
        val durationMinutes = EditText(this).apply {
            hint = ui("native.time_limit")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val password = EditText(this).apply {
            hint = ui("native.password_12")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val confirmPassword = EditText(this).apply {
            hint = ui("native.confirm_password")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val questions = mutableListOf<EdxQuestion>()
        val addQuestionButton = Button(this).apply {
            text = ui("native.add_question")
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
            .setTitle(ui("native.create_title"))
            .setMessage(ui("native.create_help"))
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(ui("native.cancel")) { _, _ ->
                password.text.clear()
                confirmPassword.text.clear()
            }
            .setOnCancelListener {
                password.text.clear()
                confirmPassword.text.clear()
            }
            .setPositiveButton(ui("native.create_button")) { _, _ ->
                val passwordChars = password.takePasswordChars()
                val confirmationChars = confirmPassword.takePasswordChars()
                if (!passwordChars.contentEquals(confirmationChars)) {
                    statusValue = ui("native.password_mismatch")
                    passwordChars.fill('\u0000')
                    confirmationChars.fill('\u0000')
                    return@setPositiveButton
                }
                confirmationChars.fill('\u0000')
                if (passwordChars.size < 12) {
                    statusValue = ui("native.password_min")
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
                    statusValue = ui("native.duration_error")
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
                    statusValue = validation.exceptionOrNull()?.message ?: ui("native.question_needed")
                    passwordChars.fill('\u0000')
                    return@setPositiveButton
                }
                statusValue = ui("native.building")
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
            ui("native.single"),
            ui("native.multiple"),
            ui("native.true_false"),
            ui("native.short")
        )
        val questionTypes = arrayOf(
            EdxQuestionType.SINGLE_CHOICE,
            EdxQuestionType.MULTIPLE_CHOICE,
            EdxQuestionType.TRUE_FALSE,
            EdxQuestionType.SHORT_ANSWER
        )
        AlertDialog.Builder(this)
            .setTitle(ui("native.choose_type"))
            .setItems(types) { _, selected ->
                showQuestionEditor(questionTypes[selected], onSave)
            }
            .setNegativeButton(ui("native.cancel"), null)
            .show()
    }

    private fun showQuestionEditor(type: EdxQuestionType, onSave: (EdxQuestion) -> Unit) {
        val prompt = EditText(this).apply {
            hint = ui("native.prompt")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
        }
        val options = EditText(this).apply {
            hint = ui("native.options")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            setText("Option A\nOption B")
        }
        val points = EditText(this).apply {
            hint = ui("native.points")
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("1")
        }
        val required = CheckBox(this).apply {
            text = ui("native.required")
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
            EdxQuestionType.SINGLE_CHOICE -> ui("native.add_single")
            EdxQuestionType.MULTIPLE_CHOICE -> ui("native.add_multiple")
            EdxQuestionType.TRUE_FALSE -> ui("native.add_true_false")
            EdxQuestionType.SHORT_ANSWER -> ui("native.add_short")
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(ui("native.cancel"), null)
            .setPositiveButton(ui("native.add")) { _, _ ->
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
                        ui("native.short_error")
                    } else {
                        ui("native.choice_error")
                    }
                    return@setPositiveButton
                }
                val pointValue = points.text.toString().toIntOrNull()?.takeIf { it in 1..100 }
                if (pointValue == null) {
                    statusValue = ui("native.points_error")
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
            statusValue = ui("native.import_first")
            return
        }
        val validation = runCatching { exam.validate(allowDraft = false) }
        if (validation.isFailure) {
            statusValue = validation.exceptionOrNull()?.message ?: ui("native.no_questions")
            return
        }
        startActivity(
            Intent(this, ExamSessionActivity::class.java)
                .putExtra(ExamSessionActivity.EXTRA_EXAM_JSON, exam.toJson())
                .putExtra(ExamSessionActivity.EXTRA_LANGUAGE, appLanguageValue)
                .putExtra(ExamSessionActivity.EXTRA_APPEARANCE_PROFILE, appearanceProfileValue.name)
                .putExtra(ExamSessionActivity.EXTRA_NATIVE_TYPEFACE_PROFILE, nativeTypefaceProfileValue.name)
        )
    }

    private fun EditText.takePasswordChars(): CharArray {
        val editable = text
        val result = CharArray(editable.length)
        TextUtils.getChars(editable, 0, editable.length, result, 0)
        editable.clear()
        return result
    }

    private fun promptEdxPassword(uri: Uri) {
        val password = EditText(this).apply {
            hint = "Package password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle(ui("native.unlock"))
            .setMessage(ui("native.unlock_help"))
            .setView(password)
            .setNegativeButton(ui("native.cancel")) { _, _ -> password.text.clear() }
            .setOnCancelListener { password.text.clear() }
            .setPositiveButton(ui("native.unlock_action")) { _, _ ->
                val passwordChars = password.takePasswordChars()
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
            .setTitle(ui("native.clear_title"))
            .setMessage(
                ui("native.clear_help")
            )
            .setNegativeButton(ui("native.cancel"), null)
            .setPositiveButton(ui("native.clear")) { _, _ -> clearWebsiteData() }
            .show()
    }

    private fun clearWebsiteData() {
        browserEngine.stopLoading()
        isLoadingValue = false
        browserEngine.clearWebsiteData { result ->
            runOnUiThread {
                result.onSuccess {
                    currentUrlValue = ""
                    statusValue = "Website data cleared. Allowed hosts were kept."
                    Toast.makeText(this, "Website data cleared.", Toast.LENGTH_SHORT).show()
                }.onFailure { error ->
                    statusValue = "Could not clear website data: ${error.message ?: "unknown error"}"
                }
            }
        }
    }

    private fun scanExamQr() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        statusValue = ui("status.qr_opening")
        GmsBarcodeScanning.getClient(this, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val scannedValue = barcode.rawValue?.trim()
                val parsed = scannedValue?.let(ExamUrlPolicy::parseInitialUrl)
                when {
                    parsed == null -> statusValue = ui("status.invalid_https")
                    !NativeExamUrlPolicy.allowsMainFrameNavigation(
                        parsed.first.toString(), setOf(parsed.second.host)
                    ) -> statusValue = ui("status.invalid_https")
                    else -> {
                        addressValue = parsed.first.toString()
                        statusValue = ui("status.qr_review")
                    }
                }
            }
            .addOnCanceledListener {
                statusValue = ui("status.qr_cancelled")
            }
            .addOnFailureListener {
                statusValue = ui("status.qr_unavailable")
            }
    }

    private fun handleQrImageSelection(uri: Uri?) {
        if (uri == null) {
            statusValue = ui("status.qr_image_cancelled")
            return
        }
        if (!uri.scheme.equals("content", ignoreCase = true)) {
            statusValue = ui("status.qr_image_unreadable")
            return
        }

        statusValue = ui("status.qr_image_decoding")
        qrImageDecodeExecutor.submit {
            val decoded = runCatching { decodeQrImage(uri) }.getOrNull()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (decoded.isNullOrBlank()) {
                    statusValue = ui("status.qr_image_no_code")
                    return@runOnUiThread
                }
                val parsed = ExamUrlPolicy.parseInitialUrl(decoded.trim())
                if (parsed == null) {
                    statusValue = ui("status.qr_image_invalid")
                    return@runOnUiThread
                }
                val normalizedUrl = parsed.first.toString()
                if (!NativeExamUrlPolicy.allowsMainFrameNavigation(
                        normalizedUrl, setOf(parsed.second.host)
                    )
                ) {
                    statusValue = ui("status.qr_image_invalid")
                    return@runOnUiThread
                }
                addressValue = normalizedUrl
                statusValue = ui("status.qr_review")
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
            return org.exambrodx.security.QrCodeDecoder.decodePixels(width, height, pixels)
        } finally {
            bitmap.recycle()
        }
    }

    private fun openAddress(rawAddress: String) {
        val parsed = ExamUrlPolicy.parseInitialUrl(rawAddress)
        if (parsed == null) {
            statusValue = ui("status.invalid_https")
            return
        }
        if (!NativeExamUrlPolicy.allowsMainFrameNavigation(
                parsed.first.toString(), setOf(parsed.second.host)
            )
        ) {
            statusValue = ui("status.invalid_https")
            return
        }
        examOrigin = parsed.second
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        allowedHosts = saved.toSet() + parsed.second.host
        statusValue = AppLanguage.fromTag(appLanguageValue).text("status.opening_host") + parsed.second.host
        progressValue = 0
        isLoadingValue = true
        browserEngine.loadUrl(parsed.first.toString())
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
            hint = ui("native.host_hint")
            setText(saved.sorted().joinToString("\n"))
            contentDescription = ui("native.host_desc")
        }
        AlertDialog.Builder(this)
            .setTitle(ui("native.allowed"))
            .setMessage(ui("native.allowed_help"))
            .setView(editor)
            .setNegativeButton(ui("native.cancel"), null)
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
        if (::browserEngine.isInitialized) {
            ExamBridgeSnapshot.update(statusValue, browserEngine.currentUrl, allowedHosts.size)
            browserEngine.onPause()
        }
        super.onPause()
    }

    private fun refreshPrivateDnsStatus() {
        val manager = getSystemService(ConnectivityManager::class.java)
        val properties = manager?.activeNetwork?.let { manager.getLinkProperties(it) }
        val description = SystemDnsStatus.from(properties).description
        runOnUiThread { privateDnsStatusValue = description }
    }

    override fun onStart() {
        super.onStart()
        val manager = getSystemService(ConnectivityManager::class.java) ?: return
        if (!privateDnsCallbackRegistered) {
            runCatching { manager.registerDefaultNetworkCallback(privateDnsNetworkCallback) }
                .onSuccess { privateDnsCallbackRegistered = true }
                .onFailure {
                    privateDnsStatusValue = "Private DNS status unavailable; Android network callback could not be registered."
                }
        }
        refreshPrivateDnsStatus()
    }

    override fun onStop() {
        if (privateDnsCallbackRegistered) {
            runCatching {
                getSystemService(ConnectivityManager::class.java)
                    ?.unregisterNetworkCallback(privateDnsNetworkCallback)
            }
            privateDnsCallbackRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refreshPrivateDnsStatus()
        if (::browserEngine.isInitialized) browserEngine.onResume()
    }

    override fun onDestroy() {
        pendingEdxBytes?.fill(0)
        pendingEdxBytes = null
        pendingFileCallback = null
        DiagnosticLogStore.info(applicationContext, "Activity", "MainActivity destroyed")
        if (::browserEngine.isInitialized) browserEngine.destroy()
        qrImageDecodeExecutor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val PREFERENCES = "exambrodx_local_preferences"
        private const val APPEARANCE_PROFILE_KEY = "appearance_profile"
        private const val NATIVE_TYPEFACE_PROFILE_KEY = "native_typeface_profile"
        private const val APP_LANGUAGE_KEY = "app_language"
        private const val ALLOWED_HOSTS_KEY = "allowed_exact_https_hosts"
        private const val EXAM_SHORTCUTS_KEY = "local_exam_shortcuts"
        private const val MAX_EDX_PACKAGE_BYTES = 64 * 1024 * 1024
        private const val CURRENT_URL_KEY = "exambrodx_current_url"
        private const val EXTRA_OPEN_DIAGNOSTIC_LOGS = "org.exambrodx.OPEN_DIAGNOSTIC_LOGS"
        private const val SELECTED_TAB_KEY = "exambrodx_selected_tab"
    }
}
