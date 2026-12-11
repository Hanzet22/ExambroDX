package org.exambrodx

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.ByteArrayOutputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.exambrodx.security.EdxExamDocument
import org.exambrodx.security.EdxOption
import org.exambrodx.security.EdxPackageCodec
import org.exambrodx.security.EdxQuestion
import org.exambrodx.security.EdxQuestionType

/**
 * Standalone authoring surface for .edx exam content. Collects the exam
 * document and hands it back as JSON; final packaging stays in MainActivity.
 * Existing .edx packages can be imported with their password, edited here,
 * and re-exported through the normal save flow; the password is used only
 * for decryption and is wiped immediately afterwards.
 */
class EdxAuthoringActivity : ComponentActivity() {
    private lateinit var language: AppLanguage
    private val questions = mutableListOf<EdxQuestion>()
    private var authoredTitle = ""
    private var authoredDescription = ""
    private var authoredInstructions = ""
    private var authoredDurationText = ""
    private var pendingImportUri: Uri? = null

    private val importEdxDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            return@registerForActivityResult
        }
        pendingImportUri = uri
        promptImportPassword()
    }

    private val importJsonDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            return@registerForActivityResult
        }
        Thread {
            val result = runCatching {
                readImportText(uri)?.let { text -> CommunityExamJson.parse(text) }
                    ?: error("Unable to read selected file.")
            }
            runOnUiThread {
                result.onSuccess { mapped ->
                    val exam = EdxExamDocument(
                        title = mapped.title,
                        description = mapped.description,
                        questions = mapped.questions
                    )
                    val validation = runCatching { exam.validate(allowDraft = false) }
                    if (validation.isFailure) {
                        Toast.makeText(
                            this,
                            "${language.text("authoring.json_import_failed")}: " +
                                (validation.exceptionOrNull()?.message ?: "unknown error"),
                            Toast.LENGTH_LONG
                        ).show()
                        return@runOnUiThread
                    }
                    questions.clear()
                    questions.addAll(mapped.questions)
                    authoredTitle = mapped.title
                    authoredDescription = mapped.description
                    Toast.makeText(
                        this,
                        "${questions.size} ${language.text("authoring.json_import_success")}",
                        Toast.LENGTH_LONG
                    ).show()
                    showAuthoringDialog()
                }.onFailure { error ->
                    Toast.makeText(
                        this,
                        "${language.text("authoring.json_import_failed")}: ${error.message ?: "unknown error"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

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
            setText(authoredTitle)
        }
        val description = EditText(this).apply {
            hint = language.text("native.description_optional")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            setText(authoredDescription)
        }
        val instructions = EditText(this).apply {
            hint = language.text("native.instructions_optional")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            setText(authoredInstructions)
        }
        val durationMinutes = EditText(this).apply {
            hint = language.text("native.time_limit")
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(authoredDurationText)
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
        val reviewQuestionsButton = Button(this).apply {
            text = "${language.text("authoring.review_questions")} — ${questions.size}"
            setOnClickListener { showQuestionReviewDialog() }
        }
        val importEdxButton = Button(this).apply {
            text = language.text("authoring.import_edx")
            setOnClickListener { launchImport() }
        }
        val importJsonButton = Button(this).apply {
            text = language.text("authoring.import_json")
            setOnClickListener { launchJsonImport() }
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(title, matchWrap())
            addView(description, matchWrap())
            addView(instructions, matchWrap())
            addView(durationMinutes, matchWrap())
            addView(addQuestionButton, matchWrap())
            addView(reviewQuestionsButton, matchWrap())
            addView(importEdxButton, matchWrap())
            addView(importJsonButton, matchWrap())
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
        authoredTitle = title
        authoredDescription = description
        authoredInstructions = instructions
        authoredDurationText = durationText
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

    private fun showQuestionReviewDialog() {
        if (questions.isEmpty()) {
            Toast.makeText(this, language.text("native.question_needed"), Toast.LENGTH_LONG).show()
            return
        }
        val labels = questions.mapIndexed { index, question ->
            "${index + 1}. ${question.prompt.take(80)} (${question.type})"
        }
        AlertDialog.Builder(this)
            .setTitle(language.text("authoring.review_questions"))
            .setItems(labels.toTypedArray()) { _, which ->
                showQuestionActionDialog(which)
            }
            .setNegativeButton(language.text("native.cancel"), null)
            .show()
    }

    private fun showQuestionActionDialog(index: Int) {
        val options = arrayOf(language.text("authoring.edit"), language.text("authoring.delete"))
        AlertDialog.Builder(this)
            .setTitle(questions[index].prompt.take(120))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showQuestionEditor(questions[index].type, index)
                    else -> {
                        questions.removeAt(index)
                        showQuestionReviewDialog()
                    }
                }
            }
            .setNegativeButton(language.text("native.cancel"), null)
            .show()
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
                showQuestionEditor(questionTypes[selected], onSave = onSave)
            }
            .setNegativeButton(language.text("native.cancel"), null)
            .show()
    }

    private fun showQuestionEditor(
        type: EdxQuestionType,
        editIndex: Int = -1,
        onSave: ((EdxQuestion) -> Unit)? = null
    ) {
        val existing = questions.getOrNull(editIndex)
        val prompt = EditText(this).apply {
            hint = language.text("native.prompt")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            setText(existing?.prompt.orEmpty())
        }
        val options = EditText(this).apply {
            hint = language.text("native.options")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            setText(
                when {
                    existing != null && existing.options.isNotEmpty() ->
                        existing.options.joinToString("\n") { it.text }
                    type == EdxQuestionType.SHORT_ANSWER -> ""
                    else -> "Option A\nOption B"
                }
            )
            isEnabled = type != EdxQuestionType.SHORT_ANSWER && type != EdxQuestionType.TRUE_FALSE
        }
        val points = EditText(this).apply {
            hint = language.text("native.points")
            inputType = InputType.TYPE_CLASS_NUMBER
            setText((existing?.points ?: 1).toString())
        }
        val answerKey = EditText(this).apply {
            hint = language.text("native.answer_key")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = if (type == EdxQuestionType.SHORT_ANSWER) 2 else 1
            setText(existing?.answerKey.toKeyFieldText(type))
        }
        val explanation = EditText(this).apply {
            hint = language.text("native.explanation")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            setText(existing?.explanation.orEmpty())
        }
        val required = CheckBox(this).apply {
            text = language.text("native.required")
            isChecked = existing?.required ?: true
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(prompt, matchWrap())
            if (type == EdxQuestionType.SINGLE_CHOICE || type == EdxQuestionType.MULTIPLE_CHOICE) {
                addView(options, matchWrap())
            }
            addView(points, matchWrap())
            addView(answerKey, matchWrap())
            addView(explanation, matchWrap())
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
                val optionIds = optionTexts.mapIndexed { index, _ ->
                    if (type == EdxQuestionType.TRUE_FALSE) {
                        if (index == 0) "true" else "false"
                    } else "o${index + 1}"
                }
                val parsedAnswerKey = when (type) {
                    EdxQuestionType.SHORT_ANSWER -> answerKey.text.toString().lineSequence()
                        .map(String::trim).filter(String::isNotBlank).toList()
                    else -> {
                        val entries = answerKey.text.toString().split(',')
                            .map(String::trim).filter(String::isNotBlank)
                        val numbers = entries.map(String::toIntOrNull)
                        val invalid = numbers.any { parsed -> parsed == null || parsed < 1 || parsed > optionIds.size }
                        if (invalid) {
                            Toast.makeText(this, language.text("native.answer_key_error"), Toast.LENGTH_LONG).show()
                            return@setPositiveButton
                        }
                        numbers.map { optionIds[requireNotNull(it) - 1] }
                    }
                }
                val question = EdxQuestion(
                    id = existing?.id
                        ?: "q_${java.util.UUID.randomUUID().toString().replace("-", "")}",
                    prompt = prompt.text.toString().trim(),
                    type = type,
                    required = required.isChecked,
                    points = pointValue,
                    options = optionTexts.mapIndexed { index, text ->
                        EdxOption(id = optionIds[index], text = text)
                    },
                    answerKey = parsedAnswerKey,
                    explanation = explanation.text.toString().trim()
                )
                if (onSave != null) {
                    onSave(question)
                } else if (editIndex >= 0) {
                    questions[editIndex] = question
                }
            }
            .show()
    }

    private fun launchImport() {
        importEdxDocument.launch(arrayOf("application/vnd.exambrodx.edx", "application/octet-stream"))
    }

    private fun launchJsonImport() {
        importJsonDocument.launch(arrayOf("application/json", "application/octet-stream", "text/*"))
    }

    private fun readImportText(uri: Uri): String? {
        contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0
            var read = input.read(chunk)
            while (read >= 0) {
                total += read
                require(total <= MAX_IMPORT_TEXT_BYTES) { "The JSON exam exceeds the 8 MB size limit." }
                buffer.write(chunk, 0, read)
                read = input.read(chunk)
            }
            return buffer.toString("UTF-8")
        } ?: return null
    }

    private fun promptImportPassword() {
        val password = EditText(this).apply {
            hint = language.text("native.password_12")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle(language.text("native.unlock"))
            .setMessage(language.text("native.unlock_help"))
            .setView(password)
            .setNegativeButton(language.text("native.cancel")) { _, _ ->
                password.text.clear()
                pendingImportUri = null
            }
            .setOnCancelListener {
                password.text.clear()
                pendingImportUri = null
            }
            .setPositiveButton(language.text("native.unlock_action")) { _, _ ->
                val passwordChars = password.takePasswordChars()
                val uri = pendingImportUri
                pendingImportUri = null
                if (uri == null) {
                    passwordChars.fill('\u0000')
                    return@setPositiveButton
                }
                Thread {
                    val result = runCatching {
                        val bytes = readPackageBytes(uri)
                        try {
                            EdxPackageCodec.inspect(bytes, passwordChars)
                        } finally {
                            bytes.fill(0)
                        }
                    }
                    passwordChars.fill('\u0000')
                    runOnUiThread {
                        result.onSuccess { info ->
                            questions.clear()
                            questions.addAll(info.exam.questions)
                            authoredTitle = info.exam.title
                            authoredDescription = info.exam.description
                            authoredInstructions = info.exam.instructions
                            authoredDurationText = info.exam.durationSeconds
                                ?.let { (it / 60).toString() }
                                .orEmpty()
                            Toast.makeText(
                                this,
                                "${questions.size} ${language.text("authoring.import_success")}",
                                Toast.LENGTH_LONG
                            ).show()
                            showAuthoringDialog()
                        }.onFailure { error ->
                            Toast.makeText(
                                this,
                                "${language.text("authoring.import_failed")}: ${error.message ?: "unknown error"}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }.start()
            }
            .show()
    }

    private fun readPackageBytes(uri: Uri): ByteArray {
        contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0
            var read = input.read(chunk)
            while (read >= 0) {
                total += read
                require(total <= MAX_IMPORT_BYTES) { "Package exceeds the 64 MB size limit." }
                buffer.write(chunk, 0, read)
                read = input.read(chunk)
            }
            return buffer.toByteArray()
        } ?: error("Unable to read selected file.")
    }

    private fun List<String>?.toKeyFieldText(type: EdxQuestionType): String = when (this) {
        null -> ""
        else -> when (type) {
            EdxQuestionType.SHORT_ANSWER -> joinToString("\n")
            else -> mapNotNull { key ->
                when (key) {
                    "true" -> "1"
                    "false" -> "2"
                    else -> key.removePrefix("o").toIntOrNull()?.toString()
                }
            }.joinToString(", ")
        }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun EditText.takePasswordChars(): CharArray {
        val editable = text
        val result = CharArray(editable.length)
        TextUtils.getChars(editable, 0, editable.length, result, 0)
        editable.clear()
        return result
    }

    companion object {
        const val EXTRA_LANGUAGE = "org.exambrodx.extra.LANGUAGE"
        const val EXTRA_EXAM_JSON = "org.exambrodx.extra.AUTHORED_EXAM_JSON"
        const val EXTRA_SUGGESTED_NAME = "org.exambrodx.extra.AUTHORED_NAME"
        private const val STATE_QUESTIONS = "org.exambrodx.state.AUTHORED_QUESTIONS"
        private const val MAX_IMPORT_BYTES = 64 * 1024 * 1024
        private const val MAX_IMPORT_TEXT_BYTES = 8 * 1024 * 1024
        private val FORMAT = Json { ignoreUnknownKeys = false }
    }
}
