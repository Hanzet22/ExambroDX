package org.exambrodx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.exambrodx.security.ExamUrlPolicy
import org.exambrodx.security.NativeExamUrlPolicy

internal data class ExamCandidate(val label: String, val url: String)

internal object ExamDirectory {
    val CANDIDATES: List<ExamCandidate> = listOf(
        ExamCandidate("Furmony", "https://furmony.com"),
        ExamCandidate("Furpolis", "https://furpolis.com"),
        ExamCandidate("Gran Turismo", "https://gran-turismo.com"),
        ExamCandidate("Oracle", "https://www.oracle.com"),
        ExamCandidate("SMKN 1 Mandau", "https://smkn1mandau.vercel.app"),
        ExamCandidate(
            "Google Forms",
            "https://docs.google.com/forms/d/e/1FAIpQLSc-E7_qjC0zAVH9l-gybDmvFewW0GkMjP5l45dBpIazuDgP-g/viewform"
        ),
        ExamCandidate("Google", "https://www.google.com"),
        ExamCandidate("Brave Search", "https://search.brave.com"),
        ExamCandidate("IWAG Furries ID", "https://iwag.furries.id"),
        ExamCandidate("Furries ID", "https://furries.id"),
        ExamCandidate("Anthro ID", "https://anthro.id")
    )

    fun candidateHosts(): Set<String> =
        CANDIDATES.mapNotNull { ExamUrlPolicy.parseInitialUrl(it.url)?.second?.host }.toSet()

    fun isValid(candidate: ExamCandidate, hosts: Set<String>): Boolean =
        NativeExamUrlPolicy.allowsMainFrameNavigation(candidate.url, hosts)
}

@Composable
internal fun ExamDirectoryScreen(
    language: String,
    appearanceProfile: AppearanceProfile,
    nativeTypefaceProfile: NativeTypefaceProfile,
    onSelect: (ExamCandidate) -> Unit
) {
    val locale = AppLanguage.fromTag(language)
    var filter by remember { mutableStateOf("") }
    val hosts = remember { ExamDirectory.candidateHosts() }

    ExambroDxTheme(profile = appearanceProfile, nativeTypefaceProfile = nativeTypefaceProfile) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = ExambroSpacing.large, vertical = ExambroSpacing.large),
                verticalArrangement = Arrangement.spacedBy(ExambroSpacing.medium)
            ) {
                Text(
                    locale.text("directory.title"),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    locale.text("directory.subtitle"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    locale.text(
                        if (NativeExamUrlPolicy.usesNativeEngine) {
                            "directory.engine_native"
                        } else {
                            "directory.engine_fallback"
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    label = { Text(locale.text("directory.search")) },
                    modifier = Modifier.fillMaxWidth()
                )
                val filtered = ExamDirectory.CANDIDATES.filter { candidate ->
                    filter.isBlank() ||
                        candidate.label.contains(filter, ignoreCase = true) ||
                        candidate.url.contains(filter, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(ExambroSpacing.small)
                ) {
                    items(filtered, key = { it.url }) { candidate ->
                        val valid = remember(candidate.url) {
                            ExamDirectory.isValid(candidate, hosts)
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .padding(ExambroSpacing.medium),
                                horizontalArrangement = Arrangement.spacedBy(ExambroSpacing.medium),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(ExambroSpacing.xSmall)
                                ) {
                                    Text(
                                        candidate.label,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        candidate.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AssistChip(
                                    onClick = { if (valid) onSelect(candidate) },
                                    enabled = valid,
                                    label = {
                                        Text(locale.text(if (valid) "directory.valid" else "directory.blocked"))
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(ExambroSpacing.medium),
                                verticalArrangement = Arrangement.spacedBy(ExambroSpacing.xSmall)
                            ) {
                                Text(
                                    locale.text("directory.blocked_note"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    locale.text("directory.exact_host"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
