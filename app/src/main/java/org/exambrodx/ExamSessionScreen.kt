package org.exambrodx

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale
import org.exambrodx.security.EdxExamDocument
import org.exambrodx.security.EdxQuestion
import org.exambrodx.security.EdxQuestionType

/**
 * WCAG 2.2.1 (Timing Adjustable) / EN 301 549 11.2.4.1: well before an exam
 * timer runs out, the student is warned politely at five minutes and one
 * minute remaining. Returns the i18n key for the warning at exactly those
 * marks, or null for every other second.
 */
internal fun examTimeoutWarningKey(remainingSeconds: Int): String? = when (remainingSeconds) {
    300 -> "session.time_warning_5m"
    60 -> "session.time_warning_1m"
    else -> null
}

@Composable
internal fun ExamSessionScreen(
    exam: EdxExamDocument,
    language: String,
    appearanceProfile: AppearanceProfile,
    nativeTypefaceProfile: NativeTypefaceProfile,
    onExit: () -> Unit,
    onFinish: () -> Unit
) {
    var answers by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var timedOut by rememberSaveable { mutableStateOf(false) }
    var showSubmitConfirmation by rememberSaveable { mutableStateOf(false) }
    var timeoutWarningKey by rememberSaveable { mutableStateOf<String?>(null) }
    var remainingSeconds by rememberSaveable { mutableIntStateOf(exam.durationSeconds ?: -1) }
    var deadlineElapsedRealtime by rememberSaveable {
        mutableLongStateOf(exam.durationSeconds?.let { SystemClock.elapsedRealtime() + it * 1_000L } ?: -1L)
    }
    val locale = AppLanguage.fromTag(language)
    val answeredCount = answers.count { (_, value) -> value.isNotBlank() }
    val requiredUnanswered = exam.questions.count { question ->
        question.required && answers[question.id].isNullOrBlank()
    }

    LaunchedEffect(deadlineElapsedRealtime, submitted) {
        while (deadlineElapsedRealtime >= 0 && !submitted) {
            val remainingMillis = deadlineElapsedRealtime - SystemClock.elapsedRealtime()
            val seconds = ((remainingMillis.coerceAtLeast(0L) + 999L) / 1_000L).toInt()
            remainingSeconds = seconds
            examTimeoutWarningKey(seconds)?.let { timeoutWarningKey = it }
            if (seconds == 0) {
                timedOut = true
                submitted = true
                break
            }
            delay(minOf(1_000L, remainingMillis.coerceAtLeast(1L)))
        }
    }

    ExambroDxTheme(
        profile = appearanceProfile,
        nativeTypefaceProfile = nativeTypefaceProfile
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(locale.text("session.title"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    TextButton(onClick = onFinish, modifier = Modifier.heightIn(min = 48.dp)) { Text(locale.text("zsr.finish")) }
                }
                Text(exam.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                if (exam.description.isNotBlank()) Text(exam.description)
                if (exam.instructions.isNotBlank()) {
                    Card(Modifier.fillMaxWidth()) {
                        Text(exam.instructions, Modifier.padding(14.dp))
                    }
                }
                Text(
                    if (submitted) {
                        if (timedOut) locale.text("session.time_expired") else locale.text("session.submitted")
                    } else locale.text("session.in_progress").replace("{answered}", answeredCount.toString()).replace("{total}", exam.questions.size.toString()),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                if (remainingSeconds >= 0 && !submitted) {
                    val timeLabel = String.format(Locale.ROOT, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)
                    Text(locale.text("session.time_remaining").replace("{value}", timeLabel), style = MaterialTheme.typography.titleMedium)
                }
                timeoutWarningKey?.let { key ->
                    Text(
                        locale.text(key),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                exam.questions.forEachIndexed { index, question ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(locale.text("session.question").replace("{number}", (index + 1).toString()).replace("{points}", question.points.toString()), style = MaterialTheme.typography.labelMedium)
                            Text(question.prompt, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                            when (question.type) {
                                EdxQuestionType.SINGLE_CHOICE, EdxQuestionType.TRUE_FALSE -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        question.options.forEach { option ->
                                            val selected = answers[question.id] == option.id
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .selectable(
                                                        selected = selected,
                                                        enabled = !submitted,
                                                        role = Role.RadioButton,
                                                        onClick = {
                                                            answers = answers + (question.id to option.id)
                                                        }
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                RadioButton(
                                                    selected = selected,
                                                    enabled = !submitted,
                                                    onClick = null
                                                )
                                                Text(option.text)
                                            }
                                        }
                                    }
                                }
                                EdxQuestionType.MULTIPLE_CHOICE -> {
                                    val selected = answers[question.id].orEmpty().split('|').filter(String::isNotBlank).toSet()
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        question.options.forEach { option ->
                                            val isSelected = option.id in selected
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .toggleable(
                                                        value = isSelected,
                                                        enabled = !submitted,
                                                        role = Role.Checkbox,
                                                        onValueChange = { checked ->
                                                            val next = if (checked) selected + option.id else selected - option.id
                                                            answers = answers + (question.id to next.sorted().joinToString("|"))
                                                        }
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = isSelected,
                                                    enabled = !submitted,
                                                    onCheckedChange = null
                                                )
                                                Text(option.text)
                                            }
                                        }
                                    }
                                }
                                EdxQuestionType.SHORT_ANSWER -> {
                                    OutlinedTextField(
                                        value = answers[question.id].orEmpty(),
                                        onValueChange = { answers = answers + (question.id to it) },
                                        enabled = !submitted,
                                        modifier = Modifier.fillMaxWidth(),
                                        minLines = 2,
                                        label = { Text(locale.text("session.your_answer")) }
                                    )
                                }
                            }
                            if (submitted && question.explanation.isNotBlank()) {
                                Text(locale.text("session.explanation"), style = MaterialTheme.typography.labelMedium)
                                Text(question.explanation)
                            }
                        }
                    }
                }
                if (submitted) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(locale.text("session.recorded"), style = MaterialTheme.typography.titleMedium)
                            Text(locale.text("session.answer_count").replace("{answered}", answeredCount.toString()).replace("{total}", exam.questions.size.toString()))
                            if (exam.questions.any { it.answerKey.isNotEmpty() }) {
                                val earnedPoints = exam.questions.sumOf { question ->
                                    if (isAnswerCorrect(question, answers[question.id])) question.points else 0
                                }
                                val totalPoints = exam.questions.sumOf { it.points }
                                Text(
                                    locale.text("session.score")
                                        .replace("{score}", earnedPoints.toString())
                                        .replace("{total}", totalPoints.toString())
                                )
                            } else {
                                Text(locale.text("session.no_key"))
                            }
                        }
                    }
                    Button(onClick = onExit, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(locale.text("session.close")) }
                } else {
                    Button(
                        onClick = { showSubmitConfirmation = true },
                        enabled = exam.questions.isNotEmpty() && requiredUnanswered == 0,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(if (requiredUnanswered == 0) locale.text("session.submit") else locale.text("session.required").replace("{value}", requiredUnanswered.toString())) }
                    TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(locale.text("session.exit")) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showSubmitConfirmation) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirmation = false },
            title = { Text(locale.text("session.confirm_title")) },
            text = { Text(locale.text("session.confirm_text")) },
            confirmButton = {
                TextButton(onClick = {
                    submitted = true
                    showSubmitConfirmation = false
                }) { Text(locale.text("session.submit_short")) }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirmation = false }) { Text(locale.text("session.continue")) }
            }
        )
    }
}

private fun isAnswerCorrect(question: EdxQuestion, answer: String?): Boolean {
    val value = answer?.trim().orEmpty()
    if (value.isEmpty() || question.answerKey.isEmpty()) return false
    return when (question.type) {
        EdxQuestionType.SINGLE_CHOICE, EdxQuestionType.TRUE_FALSE -> value == question.answerKey.first()
        EdxQuestionType.MULTIPLE_CHOICE ->
            value.split('|').filter(String::isNotBlank).toSet() == question.answerKey.toSet()
        EdxQuestionType.SHORT_ANSWER -> question.answerKey.any { it.equals(value, ignoreCase = true) }
    }
}
