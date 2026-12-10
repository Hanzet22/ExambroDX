package org.exambrodx

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.exambrodx.security.EdxExamDocument
import org.exambrodx.security.EdxOption
import org.exambrodx.security.EdxQuestion
import org.exambrodx.security.EdxQuestionType

/**
 * Standalone authoring surface for .edx exam content. Collects the exam
 * document and hands it back as JSON; password handling and AES packaging
 * remain in MainActivity so authoring state never touches key material.
 */
class EdxAuthoringActivity : ComponentActivity() {
    private lateinit var language: AppLanguage
    private val questions = mutableListOf<EdxQuestion>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        language = AppLanguage.fromTag(intent.getStringExtra(EXTRA_LANGUAGE))
        savedInstanceState?.getStringArrayList(STATE_QUESTIONS)?.forEach { json ->
            runCatching { FORMAT.decodeFromString<EdxQuestion>(json) }
                .getOrNull()
                ?.let { questions.add(it) }
        }
        showAuthoringDialog()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_QUESTIONS, ArrayList(questions.map { FORMAT.encodeToString(it) }))
    }

    private fun showAuthoringDialog() {
        val title = EditText(this).apply {
            hint = language.text("native.exam_title")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val description = EditText(this).apply {
            hint = language.text("native.description_optional")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }
        val instructions = EditText(this).apply {
            hint = language.text("native.instructions_optional")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }
        val durationMinutes = EditText(this).apply {
            hint = language.text("native.time_limit")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val addQuestionButton = Button(this).apply {
            text = "${language.text("native.add_question")} — ${questions.size}"
            setOnClickListener {
                promptQuestionType { question ->
                    questions.add(question)
                    text = "${language.text("native.add_question")} — ${questions.size}"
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
        }
        AlertDialog.Builder(this)
            .setTitle(language.text("native.create_title"))
            .setMessage(language.text("native.create_help"))
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(language.text("native.cancel")) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .setPositiveButton(language.text("native.create_button")) { _, _ ->
                completeAuthoring(
                    title = title.text.toString().trim(),
                    description = description.text.toString().trim(),
                    instructions = instructions.text.toString().trim(),
                    durationText = durationMinutes.text.toString().trim()
                )
            }
            .show()
    }

    private fun completeAuthoring(
        title: String,
        description: String,
        instructions: String,
        durationText: String
    ) {
        if (title.isBlank()) {
            Toast.makeText(this, language.text("native.question_needed"), Toast.LENGTH_LONG).show()
            showAuthoringDialog()
            return
        }
        val durationSeconds = if (durationText.isBlank()) {
            null
        } else {
            durationText.toIntOrNull()?.takeIf { it in 1..1_440 }?.times(60)
        }
        if (durationText.isNotBlank() && durationSeconds == null) {
            Toast.makeText(this, language.text("native.duration_error"), Toast.LENGTH_LONG).show()
            showAuthoringDialog()
            return
        }
        val exam = EdxExamDocument(
            title = title,
            description = description,
            instructions = instructions,
            durationSeconds = durationSeconds,
            questions = questions.toList()
        )
        val validation = runCatching { exam.validate(allowDraft = false) }
        if (validation.isFailure) {
            Toast.makeText(
                this,
                validation.exceptionOrNull()?.message ?: language.text("native.question_needed"),
                Toast.LENGTH_LONG
            ).show()
            showAuthoringDialog()
            return
        }
        val safeName = title.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(64).ifBlank { "exam" }
        setResult(
            RESULT_OK,
            Intent()
                .putExtra(EXTRA_EXAM_JSON, exam.toJson())
                .putExtra(EXTRA_SUGGESTED_NAME, "$safeName.edx")
        )
        finish()
    }

    private fun promptQuestionType(onSave: (EdxQuestion) -> Unit) {
        val types = arrayOf(
            language.text("native.single"),
            language.text("native.multiple"),
            language.text("native.true_false"),
            language.text("native.short")
        )
        val questionTypes = arrayOf(
            EdxQuestionType.SINGLE_CHOICE,
            EdxQuestionType.MULTIPLE_CHOICE,
            EdxQuestionType.TRUE_FALSE,
            EdxQuestionType.SHORT_ANSWER
        )
        AlertDialog.Builder(this)
            .setTitle(language.text("native.choose_type"))
            .setItems(types) { _, selected ->
                showQuestionEditor(questionTypes[selected], onSave)
            }
            .setNegativeButton(language.text("native.cancel"), null)
            .show()
    }

    private fun showQuestionEditor(type: EdxQuestionType, onSave: (EdxQuestion) -> Unit) {
        val prompt = EditText(this).apply {
            hint = language.text("native.prompt")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
        }
        val options = EditText(this).apply {
            hint = language.text("native.options")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            setText("Option A\nOption B")
        }
        val points = EditText(this).apply {
            hint = language.text("native.points")
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("1")
        }
        val required = CheckBox(this).apply {
            text = language.text("native.required")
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
        val heading = when (type) {
            EdxQuestionType.SINGLE_CHOICE -> language.text("native.add_single")
            EdxQuestionType.MULTIPLE_CHOICE -> language.text("native.add_multiple")
            EdxQuestionType.TRUE_FALSE -> language.text("native.add_true_false")
            EdxQuestionType.SHORT_ANSWER -> language.text("native.add_short")
        }
        AlertDialog.Builder(this)
            .setTitle(heading)
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(language.text("native.cancel"), null)
            .setPositiveButton(language.text("native.add")) { _, _ ->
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
                    Toast.makeText(
                        this,
                        if (type == EdxQuestionType.SHORT_ANSWER) {
                            language.text("native.short_error")
                        } else {
                            language.text("native.choice_error")
                        },
                        Toast.LENGTH_LONG
                    ).show()
                    return@setPositiveButton
                }
                val pointValue = points.text.toString().toIntOrNull()?.takeIf { it in 1..100 }
                if (pointValue == null) {
                    Toast.makeText(this, language.text("native.points_error"), Toast.LENGTH_LONG).show()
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

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_LANGUAGE = "org.exambrodx.extra.LANGUAGE"
        const val EXTRA_EXAM_JSON = "org.exambrodx.extra.AUTHORED_EXAM_JSON"
        const val EXTRA_SUGGESTED_NAME = "org.exambrodx.extra.AUTHORED_NAME"
        private const val STATE_QUESTIONS = "org.exambrodx.state.AUTHORED_QUESTIONS"
        private val FORMAT = Json { ignoreUnknownKeys = false }
    }
}
