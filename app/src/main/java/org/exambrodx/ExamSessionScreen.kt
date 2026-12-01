package org.exambrodx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.exambrodx.security.EdxExamDocument
import org.exambrodx.security.EdxQuestionType

@Composable
internal fun ExamSessionScreen(
    exam: EdxExamDocument,
    onExit: () -> Unit
) {
    var answers by rememberSaveable { mutableStateOf(emptyMap<String, String>()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var showSubmitConfirmation by rememberSaveable { mutableStateOf(false) }
    val answeredCount = answers.count { (_, value) -> value.isNotBlank() }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("ExambroDX Exam Session", style = MaterialTheme.typography.headlineSmall)
                Text(exam.title, style = MaterialTheme.typography.titleLarge)
                if (exam.description.isNotBlank()) Text(exam.description)
                if (exam.instructions.isNotBlank()) {
                    Card(Modifier.fillMaxWidth()) {
                        Text(exam.instructions, Modifier.padding(14.dp))
                    }
                }
                Text(
                    if (submitted) "Session submitted" else "In progress · $answeredCount / ${exam.questions.size} answered",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                exam.questions.forEachIndexed { index, question ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Question ${index + 1} · ${question.points} point(s)", style = MaterialTheme.typography.labelMedium)
                            Text(question.prompt, style = MaterialTheme.typography.titleMedium)
                            when (question.type) {
                                EdxQuestionType.SINGLE_CHOICE, EdxQuestionType.TRUE_FALSE -> {
                                    question.options.forEach { option ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(
                                                selected = answers[question.id] == option.id,
                                                enabled = !submitted,
                                                onClick = { answers = answers + (question.id to option.id) }
                                            )
                                            Text(option.text)
                                        }
                                    }
                                }
                                EdxQuestionType.MULTIPLE_CHOICE -> {
                                    val selected = answers[question.id].orEmpty().split('|').filter(String::isNotBlank).toSet()
                                    question.options.forEach { option ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = option.id in selected,
                                                enabled = !submitted,
                                                onCheckedChange = { checked ->
                                                    val next = if (checked) selected + option.id else selected - option.id
                                                    answers = answers + (question.id to next.sorted().joinToString("|"))
                                                }
                                            )
                                            Text(option.text)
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
                                        label = { Text("Your answer") }
                                    )
                                }
                            }
                        }
                    }
                }
                if (submitted) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Submission recorded locally", style = MaterialTheme.typography.titleMedium)
                            Text("$answeredCount of ${exam.questions.size} questions have an answer.")
                            Text("This package does not contain an answer key, so ExambroDX does not calculate a score.")
                        }
                    }
                    Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Close session") }
                } else {
                    Button(
                        onClick = { showSubmitConfirmation = true },
                        enabled = exam.questions.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Submit exam") }
                    TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Exit session") }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showSubmitConfirmation) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirmation = false },
            title = { Text("Submit examination?") },
            text = { Text("After submission, answers in this session become read-only.") },
            confirmButton = {
                TextButton(onClick = {
                    submitted = true
                    showSubmitConfirmation = false
                }) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirmation = false }) { Text("Continue exam") }
            }
        )
    }
}
