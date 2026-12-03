package org.exambrodx

import android.webkit.WebView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.viewinterop.AndroidView

internal enum class ExamTab(val title: String, val glyph: String) {
    Home("Home", "⌂"),
    Setting("Setting", "⚙"),
    UA("UA", "UA"),
    CreateImport("Cr/Ip", "⇧"),
    About("About", "ⓘ"),
    Requirements("Requirements", "✓")
}

@Composable
internal fun ExambroBrowserScreen(
    address: String,
    onAddressChange: (String) -> Unit,
    status: String,
    progress: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    webView: WebView,
    selectedTab: ExamTab,
    onTabSelected: (ExamTab) -> Unit,
    userAgent: String,
    onUserAgentApply: (String) -> Unit,
    importedFileName: String,
    importedExamTitle: String,
    importedQuestionCount: Int,
    onImportFile: () -> Unit,
    onScanQr: () -> Unit,
    onCreateEdx: () -> Unit,
    onStartExam: () -> Unit,
    onCreateShortcut: () -> Unit,
    onOpen: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onAllowedHosts: () -> Unit,
    onClearWebsiteData: () -> Unit,
    showFlutterTools: Boolean,
    onOpenFlutterTools: () -> Unit,
    appearanceProfile: AppearanceProfile,
    onAppearanceProfileChange: (AppearanceProfile) -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit
) {
    ExambroDxTheme(profile = appearanceProfile) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                NavigationBar {
                    ExamTab.entries.filter { it != ExamTab.Requirements }.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { onTabSelected(tab) },
                            icon = { Text(tab.glyph, style = MaterialTheme.typography.labelLarge) },
                            label = { Text(AppLanguage.fromTag(language).text("nav." + when (tab) { ExamTab.Home -> "home"; ExamTab.Setting -> "settings"; ExamTab.UA -> "ua"; ExamTab.CreateImport -> "create_import"; ExamTab.About -> "about"; ExamTab.Requirements -> "requirements" }), maxLines = 1) },
                            alwaysShowLabel = true,
                            modifier = Modifier.testTag("tab-${tab.name.lowercase()}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                color = MaterialTheme.colorScheme.background
            ) {
                when (selectedTab) {
                    ExamTab.Home -> HomePage(
                        address, onAddressChange, status, progress, canGoBack, canGoForward, isLoading, webView,
                        onOpen, onBack, onForward, onReload, onStop, onImportFile, onScanQr,
                        onShowRequirements = { onTabSelected(ExamTab.Requirements) }, language = language
                    )
                    ExamTab.Setting -> SettingsPage(
                        status, onAllowedHosts, onClearWebsiteData, showFlutterTools, onOpenFlutterTools,
                        appearanceProfile, onAppearanceProfileChange, language, onLanguageChange
                    )
                    ExamTab.UA -> UserAgentPage(userAgent, onUserAgentApply, language)
                    ExamTab.Requirements -> RequirementsPage(language)
                    ExamTab.CreateImport -> CreateImportPage(
                        importedFileName, importedExamTitle, importedQuestionCount, address, onImportFile, onCreateEdx, onStartExam, onCreateShortcut
                    )
                    ExamTab.About -> AboutPage()
                }
            }
        }
    }
}

@Composable
private fun HomePage(
    address: String,
    onAddressChange: (String) -> Unit,
    status: String,
    progress: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    webView: WebView,
    onOpen: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onImportFile: () -> Unit,
    onScanQr: () -> Unit,
    onShowRequirements: () -> Unit,
    language: String
) {
    var introVisible by remember { mutableStateOf(true) }
    var linkDraft by remember(address) { mutableStateOf(address) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2200)
        introVisible = false
    }
    val locale = AppLanguage.fromTag(language)
    val isId = locale.isIndonesian
    val isMs = locale.isMalay
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = introVisible,
            enter = androidx.compose.animation.fadeIn() +
                androidx.compose.animation.scaleIn(initialScale = 0.94f),
            exit = androidx.compose.animation.fadeOut()
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("✓", style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Text("ExambroDX", style = MaterialTheme.typography.headlineMedium)
                    Text("Focused examination browser", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(locale.text("home.welcome"), style = MaterialTheme.typography.headlineSmall)
        Text(locale.text("home.tagline"), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(locale.text("home.history"), style = MaterialTheme.typography.titleMedium)
                Text(locale.text("home.no_history"),
                    style = MaterialTheme.typography.bodyMedium)
                Text(status, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        OutlinedTextField(
            value = linkDraft,
            onValueChange = { linkDraft = it; onAddressChange(it) },
            modifier = Modifier.fillMaxWidth().testTag("home-exam-link"),
            singleLine = true,
            label = { Text(locale.text("home.exam_link")) },
            placeholder = { Text("https://exam.example") }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = onImportFile, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(locale.text("home.file"), maxLines = 1)
            }
            Button(onClick = onOpen, enabled = linkDraft.startsWith("https://", ignoreCase = true),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(locale.text("home.link"), maxLines = 1)
            }
            Button(onClick = onScanQr, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(locale.text("home.scan_qr"), maxLines = 1)
            }
        }
        Button(onClick = { onAddressChange(linkDraft); onShowRequirements() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(locale.text("home.device_requirements"))
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("home.device_requirements"), style = MaterialTheme.typography.titleMedium)
                Text(locale.text("home.checks_not_run"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onShowRequirements, modifier = Modifier.fillMaxWidth()) {
                    Text(locale.text("home.open_requirements"))
                }
            }
        }
        if (!webView.url.isNullOrBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (progress in 1..99) {
                        LinearProgressIndicator(progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth())
                    }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onBack, enabled = canGoBack,
                            modifier = Modifier.weight(1f)) { Text(locale.text("browser.back")) }
                        Button(onClick = onForward, enabled = canGoForward,
                            modifier = Modifier.weight(1f)) { Text(locale.text("browser.forward")) }
                        Button(onClick = if (isLoading) onStop else onReload,
                            modifier = Modifier.weight(1f)) {
                            Text(if (isLoading) locale.text("browser.stop") else locale.text("browser.reload"))
                        }
                    }
                }
            }
            AndroidView(factory = { webView },
                modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp),
                update = { it.contentDescription = "Examination website" })
        }
    }
}

@Composable
private fun SettingsPage(
    status: String,
    onAllowedHosts: () -> Unit,
    onClearWebsiteData: () -> Unit,
    showFlutterTools: Boolean,
    onOpenFlutterTools: () -> Unit,
    appearanceProfile: AppearanceProfile,
    onAppearanceProfileChange: (AppearanceProfile) -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(AppLanguage.fromTag(language).text("settings.title"), style = MaterialTheme.typography.headlineMedium)
        Text(AppLanguage.fromTag(language).text("settings.local_only"))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.language"), style = MaterialTheme.typography.titleMedium)
                AppLanguage.entries.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable { onLanguageChange(option.tag) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = AppLanguage.fromTag(language) == option,
                            onClick = { onLanguageChange(option.tag) }
                        )
                        Text(option.label)
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.appearance"), style = MaterialTheme.typography.titleMedium)
                Text(AppLanguage.fromTag(language).text("settings.appearance_help"))
                AppearanceProfile.entries.forEach { profile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onAppearanceProfileChange(profile) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = appearanceProfile == profile,
                            onClick = { onAppearanceProfileChange(profile) }
                        )
                        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(profile.title, style = MaterialTheme.typography.bodyLarge)
                            Text(profile.description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.browser_security"), style = MaterialTheme.typography.titleMedium)
                Text("Manage exact HTTPS hostnames permitted for top-level exam navigation.")
                Button(onClick = onAllowedHosts, modifier = Modifier.fillMaxWidth()) {
                    Text(AppLanguage.fromTag(language).text("settings.allowed_hosts"))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.website_data"), style = MaterialTheme.typography.titleMedium)
                Text("Clear WebView cookies, cache, form data, site storage and history. This may sign you out.")
                Button(onClick = onClearWebsiteData, modifier = Modifier.fillMaxWidth()) {
                    Text(AppLanguage.fromTag(language).text("settings.clear_data"))
                }
            }
        }
        if (showFlutterTools) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(AppLanguage.fromTag(language).text("settings.diagnostics"), style = MaterialTheme.typography.titleMedium)
                    Text("Open the separate Flutter diagnostics surface.")
                    TextButton(onClick = onOpenFlutterTools) { Text(AppLanguage.fromTag(language).text("settings.open_diagnostics")) }
                }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UserAgentPage(current: String, onApply: (String) -> Unit, language: String) {
    var draft by remember(current) { mutableStateOf(current) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("User Agent", style = MaterialTheme.typography.headlineMedium)
        Text("The User-Agent string is sent to websites and can affect how they present their pages.")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = draft.isBlank(), onClick = { draft = "" })
                    Column {
                        Text("System default", style = MaterialTheme.typography.titleSmall)
                        Text("Use the Android System WebView default string.")
                    }
                }
                Divider()
                Text(if (language == "id") "10 Template User-Agent" else "10 User-Agent templates",
                    style = MaterialTheme.typography.titleMedium)
                val presets = listOf(
                    "System WebView default" to "",
                    "Android Chrome Mobile" to "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
                    "Android Chrome Tablet" to "Mozilla/5.0 (Linux; Android 14; Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    "Android Firefox Mobile" to "Mozilla/5.0 (Android 14; Mobile; rv:133.0) Gecko/133.0 Firefox/133.0",
                    "Android Edge Mobile" to "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36 EdgA/131.0.0.0",
                    "Desktop Chrome Linux" to "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    "Desktop Firefox Linux" to "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0",
                    "Desktop Edge Windows" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0",
                    "Safari iPadOS" to "Mozilla/5.0 (iPad; CPU OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1",
                    "Safari iPhone" to "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1"
                )
                presets.forEachIndexed { index, preset ->
                    TextButton(onClick = { draft = preset.second }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text("${index + 1}. ${preset.first}", style = MaterialTheme.typography.titleSmall)
                            Text(if (preset.second.isBlank()) "Android System WebView default" else preset.second.take(88) + "…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Divider()
                Text("Custom User-Agent", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth().testTag("custom-user-agent"),
                    minLines = 3,
                    label = { Text("User-Agent string") },
                    placeholder = { Text("Paste a custom User-Agent string") }
                )
                Button(
                    onClick = { onApply(draft.trim()) },
                    enabled = draft.isBlank() || draft.trim().length >= 20,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Apply User-Agent") }
                Text("Changes apply to future page loads. A reload may be needed.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CreateImportPage(
    importedFileName: String,
    importedExamTitle: String,
    importedQuestionCount: Int,
    address: String,
    onImportFile: () -> Unit,
    onCreateEdx: () -> Unit,
    onStartExam: () -> Unit,
    onCreateShortcut: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Create / Import", style = MaterialTheme.typography.headlineMedium)
        Text("Create or import encrypted ExambroDX .edx examination packages. Package contents use AES-256-GCM.")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Import examination file", style = MaterialTheme.typography.titleMedium)
                Text("Import an .edx package using Android's document picker. The package password is verified locally; no account or cloud service is used.")
                Text("Selected: $importedFileName", style = MaterialTheme.typography.bodySmall)
                Text("Unlocked exam: $importedExamTitle", style = MaterialTheme.typography.bodySmall)
                Text("Question count: $importedQuestionCount", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onImportFile, modifier = Modifier.fillMaxWidth()) {
                    Text("Import .edx package")
                }
                Button(onClick = onCreateEdx, modifier = Modifier.fillMaxWidth()) {
                    Text("Create encrypted .edx package")
                }
                Button(
                    onClick = onStartExam,
                    enabled = importedQuestionCount > 0,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Start exam session") }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Create local exam shortcut", style = MaterialTheme.typography.titleMedium)
                Text(if (address.isBlank()) "Enter an HTTPS exam address on Home first." else address)
                Button(
                    onClick = onCreateShortcut,
                    enabled = address.startsWith("https://", ignoreCase = true),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save current address locally") }
            }
        }
        Text(
            "Exam questions are stored in the encrypted package and rendered locally. Answers remain in the active session memory; this standalone build does not upload results or calculate scores without an answer key.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RequirementsPage(language: String) {
    val rows = listOf(
        "DND" to "Notification interruption status",
        "Keyboard" to "Default IME and physical input devices",
        "Bluetooth" to "Bluetooth adapter state",
        "Sound mode" to "Ringer and vibration state",
        "App integrity" to "Installer source and signing certificate",
        "Environment" to "Clone, virtual and root indicators",
        "Hardware" to "Physical device or emulator indicators"
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (language == "id") "Persyaratan Perangkat" else "Device Requirements",
            style = MaterialTheme.typography.headlineMedium)
        Text(if (language == "id")
            "Pemeriksaan native belum terhubung. Status tidak akan dinyatakan lulus sebelum pemeriksaan tersedia."
            else "Native device checks are not connected yet. No requirement will be marked passed until checks are available.")
        rows.forEach { (name, description) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(description, style = MaterialTheme.typography.bodySmall)
                    Text(if (language == "id") "Belum diperiksa" else "Not checked",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun AboutPage() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("About ExambroDX", style = MaterialTheme.typography.headlineMedium)
        Text("Standalone Android examination browser", style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Application", style = MaterialTheme.typography.titleMedium)
                Text("Version 0.1.0")
                Text("Minimum Android: 10 (API 29)")
                Text("Target architecture: arm64-v8a")
                Text("No ExambroDX backend, account, authentication or cloud service.")
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Browser and system", style = MaterialTheme.typography.titleMedium)
                Text("Exam pages are rendered by Android System WebView supplied and updated separately by the device provider.")
                Text("Kotlin / Java and Jetpack Compose provide the native application interface.")
                Text("The optional tools build flavor uses Flutter for the separate diagnostics surface; the standard browser build does not bundle Flutter.")
                Text("Native .edx packages use AES-256-GCM with password-based key derivation. See the format documentation for v1 details and current package limitations.")
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("License and warranty", style = MaterialTheme.typography.titleMedium)
                Text("ExambroDX core source code: GNU Affero General Public License v3.0 only (AGPL-3.0-only).")
                Text("The software is provided without warranty as described by the license. Third-party components retain their own licenses.")
                Text("See the repository LICENSE and third-party notices for full legal terms and attributions.")
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Privacy and security", style = MaterialTheme.typography.titleMedium)
                Text("No hidden telemetry or collection of exam credentials. Navigation policy and website data controls are handled locally.")
                Text("Security restrictions are not a guarantee that a personal device is tamper-proof or that every external exam website is safe.")
            }
        }
    }
}
