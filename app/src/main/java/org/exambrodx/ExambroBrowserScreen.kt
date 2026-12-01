package org.exambrodx

import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
internal fun ExambroBrowserScreen(
    address: String,
    onAddressChange: (String) -> Unit,
    status: String,
    progress: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    webView: WebView,
    onOpen: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onAllowedHosts: () -> Unit,
    onClearWebsiteData: () -> Unit,
    onOpenFlutterTools: () -> Unit
) {
    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("ExambroDX", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "NATIVE EXAM BROWSER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        if (progress in 1..99) "LOADING" else "READY",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "EXAMINATION ADDRESS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = onAddressChange,
                            modifier = Modifier.fillMaxWidth().testTag("exam-address"),
                            singleLine = true,
                            label = { Text("HTTPS address") },
                            placeholder = { Text("https://exam.example") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(onGo = { onOpen() }),
                            supportingText = { Text("HTTPS addresses only") }
                        )
                        Button(
                            onClick = onOpen,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            enabled = address.isNotBlank()
                        ) {
                            Text("Open examination page")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        enabled = canGoBack,
                        modifier = Modifier.weight(1f)
                    ) { Text("Back") }
                    OutlinedButton(
                        onClick = onForward,
                        enabled = canGoForward,
                        modifier = Modifier.weight(1f)
                    ) { Text("Forward") }
                    Button(
                        onClick = if (progress in 1..99) onStop else onReload,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (progress in 1..99) "Stop" else "Reload") }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        if (progress in 1..99) {
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            status,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                AndroidView(
                    factory = { webView },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    update = { it.contentDescription = "Examination website" }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onAllowedHosts) { Text("Allowed hosts") }
                    TextButton(onClick = onClearWebsiteData) { Text("Clear website data") }
                }
                Button(
                    onClick = onOpenFlutterTools,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Open Flutter diagnostics")
                }
            }
        }
    }
}
