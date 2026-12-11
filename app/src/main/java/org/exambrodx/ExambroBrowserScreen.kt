package org.exambrodx

import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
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
    browserView: View,
    currentUrl: String?,
    selectedTab: ExamTab,
    onTabSelected: (ExamTab) -> Unit,
    userAgent: String,
    onUserAgentApply: (String) -> Unit,
    importedFileName: String,
    importedExamTitle: String,
    importedQuestionCount: Int,
    onImportFile: () -> Unit,
    onScanQr: () -> Unit,
    onOpenExamDirectory: () -> Unit,
    onCreateEdx: () -> Unit,
    onStartExam: () -> Unit,
    onCreateShortcut: () -> Unit,
    onOpen: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onClearWebsiteData: () -> Unit,
    onZeroStateReset: () -> Unit,
    showFlutterTools: Boolean,
    onOpenFlutterTools: () -> Unit,
    onPinApp: () -> Unit,
    onOpenDiagnosticLogs: () -> Unit,
    appearanceProfile: AppearanceProfile,
    onAppearanceProfileChange: (AppearanceProfile) -> Unit,
    nativeTypefaceProfile: NativeTypefaceProfile,
    onNativeTypefaceProfileChange: (NativeTypefaceProfile) -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit
) {
    ExambroDxTheme(profile = appearanceProfile, nativeTypefaceProfile = nativeTypefaceProfile) {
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
                            label = { Text(AppLanguage.fromTag(language).text("nav." + when (tab) { ExamTab.Home -> "home"; ExamTab.Setting -> "settings"; ExamTab.UA -> "ua"; ExamTab.CreateImport -> "create_import"; ExamTab.About -> "about"; ExamTab.Requirements -> "requirements" })) },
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
                        address, onAddressChange, status, progress, canGoBack, canGoForward, isLoading, browserView, currentUrl,
                        onOpen, onBack, onForward, onReload, onStop, onImportFile, onScanQr,
                        onShowRequirements = { onTabSelected(ExamTab.Requirements) },
                        onOpenExamDirectory = onOpenExamDirectory,
                        language = language
                    )
                    ExamTab.Setting -> SettingsPage(
                        status, onClearWebsiteData, onZeroStateReset, showFlutterTools, onOpenFlutterTools,
                        onPinApp, onOpenDiagnosticLogs, appearanceProfile, onAppearanceProfileChange,
                        nativeTypefaceProfile, onNativeTypefaceProfileChange, language, onLanguageChange
                    )
                    ExamTab.UA -> UserAgentPage(userAgent, onUserAgentApply, language)
                    ExamTab.Requirements -> RequirementsPage(language)
                    ExamTab.CreateImport -> CreateImportPage(
                        importedFileName, importedExamTitle, importedQuestionCount, address, onImportFile, onCreateEdx, onStartExam, onCreateShortcut, language
                    )
                    ExamTab.About -> AboutPage(language)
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
    browserView: View,
    currentUrl: String?,
    onOpen: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onImportFile: () -> Unit,
    onScanQr: () -> Unit,
    onShowRequirements: () -> Unit,
    onOpenExamDirectory: () -> Unit,
    language: String
) {
    var introVisible by remember { mutableStateOf(true) }
    var linkDraft by remember(address) { mutableStateOf(address) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val reducedMotion = remember {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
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
            enter = if (reducedMotion) androidx.compose.animation.EnterTransition.None
            else androidx.compose.animation.fadeIn() +
                androidx.compose.animation.scaleIn(initialScale = 0.94f),
            exit = if (reducedMotion) androidx.compose.animation.ExitTransition.None
            else androidx.compose.animation.fadeOut()
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("✓", style = MaterialTheme.typography.displayMedium, modifier = Modifier.clearAndSetSemantics { },
                        color = MaterialTheme.colorScheme.primary)
                    Text("ExambroDX", style = MaterialTheme.typography.headlineMedium)
                    Text(locale.text("intro.tagline"), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(locale.text("home.welcome"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text(locale.text("home.tagline"), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(locale.text("home.history"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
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
            isError = linkDraft.isNotBlank() && !linkDraft.startsWith("https://", ignoreCase = true),
            label = { Text(locale.text("home.exam_link")) },
            placeholder = { Text("https://exam.example") },
            supportingText = { Text(locale.text("home.address_help")) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(
                onGo = { if (linkDraft.startsWith("https://", ignoreCase = true)) onOpen() }
            )
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = onImportFile, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(locale.text("home.file"))
            }
            Button(onClick = onOpen, enabled = linkDraft.startsWith("https://", ignoreCase = true),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(locale.text("home.link"))
            }
            Button(onClick = onScanQr, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(locale.text("home.scan_qr"))
            }
        }
        Button(onClick = onOpenExamDirectory,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("home-exam-directory")) {
            Text(locale.text("home.exam_directory"))
        }
        Button(onClick = { onAddressChange(linkDraft); onShowRequirements() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(locale.text("home.device_requirements"))
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("home.device_requirements"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(locale.text("home.checks_not_run"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onShowRequirements, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(locale.text("home.open_requirements"))
                }
            }
        }
        if (!currentUrl.isNullOrBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    progressBarRangeInfo = ProgressBarRangeInfo(
                                        current = progress.toFloat(),
                                        range = 0f..100f
                                    )
                                }
                        )
                    }
                    Text(
                        status,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onBack, enabled = canGoBack,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(locale.text("browser.back")) }
                        Button(onClick = onForward, enabled = canGoForward,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(locale.text("browser.forward")) }
                        Button(onClick = if (isLoading) onStop else onReload,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text(if (isLoading) locale.text("browser.stop") else locale.text("browser.reload"))
                        }
                    }
                }
            }
            AndroidView(factory = { browserView },
                modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp),
                update = { it.contentDescription = locale.text("browser.website_content_description") })
        }
    }
}

@Composable
private fun SettingsPage(
    status: String,
    onClearWebsiteData: () -> Unit,
    onZeroStateReset: () -> Unit,
    showFlutterTools: Boolean,
    onOpenFlutterTools: () -> Unit,
    onPinApp: () -> Unit,
    onOpenDiagnosticLogs: () -> Unit,
    appearanceProfile: AppearanceProfile,
    onAppearanceProfileChange: (AppearanceProfile) -> Unit,
    nativeTypefaceProfile: NativeTypefaceProfile,
    onNativeTypefaceProfileChange: (NativeTypefaceProfile) -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(AppLanguage.fromTag(language).text("settings.title"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(AppLanguage.fromTag(language).text("settings.local_only"))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.language"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                AppLanguage.entries.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                            selected = AppLanguage.fromTag(language) == option,
                            role = Role.RadioButton,
                            onClick = { onLanguageChange(option.tag) }
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = AppLanguage.fromTag(language) == option,
                            onClick = null
                        )
                        Text(option.label)
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.appearance"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(AppLanguage.fromTag(language).text("settings.appearance_help"))
                AppearanceProfile.entries.forEach { profile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = appearanceProfile == profile,
                                role = Role.RadioButton,
                                onClick = { onAppearanceProfileChange(profile) }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = appearanceProfile == profile,
                            onClick = null
                        )
                        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(AppLanguage.fromTag(language).text("appearance.${profile.name.lowercase()}.title"), style = MaterialTheme.typography.bodyLarge)
                            Text(AppLanguage.fromTag(language).text("appearance.${profile.name.lowercase()}.description"), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.typography"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(AppLanguage.fromTag(language).text("settings.typography_help"))
                NativeTypefaceProfile.entries.forEach { option ->
                    NativeTypefaceOption(
                        option = option,
                        selected = nativeTypefaceProfile == option,
                        language = language,
                        onSelected = { onNativeTypefaceProfileChange(option) }
                    )
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.browser_security"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(AppLanguage.fromTag(language).text("settings.security_help"))
                Text(AppLanguage.fromTag(language).text("settings.hosts_provisioned"))
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.app_controls"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(AppLanguage.fromTag(language).text("settings.screen_pinning_help"))
                Button(onClick = onPinApp, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(AppLanguage.fromTag(language).text("settings.request_screen_pinning"))
                }
                TextButton(onClick = onOpenDiagnosticLogs, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(AppLanguage.fromTag(language).text("settings.open_local_logs"))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("settings.website_data"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(AppLanguage.fromTag(language).text("settings.data_help"))
                Button(onClick = onClearWebsiteData, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(AppLanguage.fromTag(language).text("settings.clear_data"))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppLanguage.fromTag(language).text("zsr.title"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(AppLanguage.fromTag(language).text("zsr.help"))
                Button(onClick = onZeroStateReset, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(AppLanguage.fromTag(language).text("zsr.reset_data"))
                }
            }
        }
        if (showFlutterTools) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(AppLanguage.fromTag(language).text("settings.diagnostics"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(AppLanguage.fromTag(language).text("settings.diagnostics_help"))
                    TextButton(onClick = onOpenFlutterTools, modifier = Modifier.heightIn(min = 48.dp)) { Text(AppLanguage.fromTag(language).text("settings.open_diagnostics")) }
                }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


@Composable
private fun NativeTypefaceOption(
    option: NativeTypefaceProfile,
    selected: Boolean,
    language: String,
    onSelected: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("typography-${option.name.lowercase()}")
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelected
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                if (option == NativeTypefaceProfile.SYSTEM_DEFAULT) {
                    AppLanguage.fromTag(language).text("typography.system_default")
                } else option.title,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "Aa Bb 0123 · ExambroDX",
                fontFamily = nativeTypefaceFamily(option),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("typography-preview-${option.name.lowercase()}")
            )
        }
    }
}

@Preview(name = "Typography options · 200% text", showBackground = true, fontScale = 2f)
@Composable
private fun NativeTypefaceOptionsLargeTextPreview() {
    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NativeTypefaceProfile.entries.forEach { option ->
                NativeTypefaceOption(
                    option = option,
                    selected = option == NativeTypefaceProfile.SYSTEM_DEFAULT,
                    language = "en-US",
                    onSelected = {}
                )
            }
        }
    }
}

@Composable
private fun UserAgentPage(current: String, onApply: (String) -> Unit, language: String) {
    var draft by remember(current) { mutableStateOf(current) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(AppLanguage.fromTag(language).text("ua.title"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(AppLanguage.fromTag(language).text("ua.description"))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = draft.isBlank(), onClick = { draft = "" })
                    Column {
                        Text(AppLanguage.fromTag(language).text("ua.system_default"), style = MaterialTheme.typography.titleSmall)
                        Text(AppLanguage.fromTag(language).text("ua.system_help"))
                    }
                }
                Divider()
                Text(AppLanguage.fromTag(language).text("ua.templates"),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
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
                    TextButton(onClick = { draft = preset.second }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Column(Modifier.fillMaxWidth()) {
                            Text("${index + 1}. ${preset.first}", style = MaterialTheme.typography.titleSmall)
                            Text(if (preset.second.isBlank()) AppLanguage.fromTag(language).text("ua.webview_default") else preset.second.take(88) + "…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Divider()
                Text(AppLanguage.fromTag(language).text("ua.custom"), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth().testTag("custom-user-agent"),
                    minLines = 3,
                    label = { Text(AppLanguage.fromTag(language).text("ua.string")) },
                    placeholder = { Text(AppLanguage.fromTag(language).text("ua.paste")) }
                )
                Button(
                    onClick = { onApply(draft.trim()) },
                    enabled = draft.isBlank() || draft.trim().length >= 20,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(AppLanguage.fromTag(language).text("ua.apply")) }
                Text(AppLanguage.fromTag(language).text("ua.future"), style = MaterialTheme.typography.bodySmall)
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
    onCreateShortcut: () -> Unit,
    language: String
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val locale = AppLanguage.fromTag(language)
        Text(locale.text("create.title"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(locale.text("create.description"))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(locale.text("create.import_title"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(locale.text("create.import_help"))
                Text(locale.text("create.selected").replace("{value}", importedFileName), style = MaterialTheme.typography.bodySmall)
                Text(locale.text("create.unlocked").replace("{value}", importedExamTitle), style = MaterialTheme.typography.bodySmall)
                Text(locale.text("create.count").replace("{value}", importedQuestionCount.toString()), style = MaterialTheme.typography.bodySmall)
                Button(onClick = onImportFile, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(locale.text("create.import_button"))
                }
                Button(onClick = onCreateEdx, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(locale.text("create.package"))
                }
                Button(
                    onClick = onStartExam,
                    enabled = importedQuestionCount > 0,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(locale.text("create.start")) }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(locale.text("create.shortcut_title"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(if (address.isBlank()) locale.text("create.shortcut_help") else address)
                Button(
                    onClick = onCreateShortcut,
                    enabled = address.startsWith("https://", ignoreCase = true),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(locale.text("create.shortcut_save")) }
            }
        }
        Text(
            locale.text("create.package_note"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RequirementsPage(language: String) {
    val locale = AppLanguage.fromTag(language)
    val rows = listOf(
        "requirements.dnd.title" to "requirements.dnd", "requirements.keyboard.title" to "requirements.keyboard",
        "requirements.bluetooth.title" to "requirements.bluetooth", "requirements.sound.title" to "requirements.sound",
        "requirements.integrity.title" to "requirements.integrity", "requirements.environment.title" to "requirements.environment",
        "requirements.hardware.title" to "requirements.hardware"
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(locale.text("requirements.title"),
            style = MaterialTheme.typography.headlineMedium)
        Text(locale.text("requirements.intro"))
        rows.forEach { (name, descriptionKey) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(locale.text(name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(locale.text(descriptionKey), style = MaterialTheme.typography.bodySmall)
                    Text(locale.text("requirements.not_checked"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun AboutPage(language: String) {
    val locale = AppLanguage.fromTag(language)
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(locale.text("about.title"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(locale.text("about.subtitle"), style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(locale.text("about.application"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(locale.text("about.version"))
                Text(locale.text("about.minimum"))
                Text(locale.text("about.architecture"))
                Text(locale.text("about.no_backend"))
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(locale.text("about.browser_system"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(locale.text("about.webview"))
                Text(locale.text("about.native_ui"))
                Text(locale.text("about.flutter"))
                Text(locale.text("about.package_crypto"))
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(locale.text("about.license"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(locale.text("about.license_text"))
                Text(locale.text("about.warranty"))
                Text(locale.text("about.notices"))
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(locale.text("about.privacy"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(locale.text("about.telemetry"))
                Text(locale.text("about.security_disclaimer"))
            }
        }
    }
}
