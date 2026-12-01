package org.exambrodx.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
enum class EdxQuestionType {
    SINGLE_CHOICE,
    MULTIPLE_CHOICE,
    TRUE_FALSE,
    SHORT_ANSWER
}

@Serializable
data class EdxOption(
    val id: String,
    val text: String
)

@Serializable
data class EdxQuestion(
    val id: String,
    val prompt: String,
    val type: EdxQuestionType,
    val options: List<EdxOption> = emptyList(),
    val required: Boolean = true,
    val points: Int = 1
)

@Serializable
data class EdxExamDocument(
    val title: String,
    val description: String = "",
    val instructions: String = "",
    val durationSeconds: Int? = null,
    val questions: List<EdxQuestion> = emptyList()
) {
    fun validate(allowDraft: Boolean = true) {
        require(title.isNotBlank() && title.length <= 120) { "Exam title must be 1–120 characters." }
        require(description.length <= 2_000) { "Exam description is too long." }
        require(instructions.length <= 5_000) { "Exam instructions are too long." }
        require(durationSeconds == null || durationSeconds in 60..86_400) {
            "Exam duration must be between 60 seconds and 24 hours."
        }
        require(questions.size <= MAX_QUESTIONS) { "An EDX exam can contain at most $MAX_QUESTIONS questions." }
        require(allowDraft || questions.isNotEmpty()) { "The exam needs at least one question before it can start." }
        val questionIds = mutableSetOf<String>()
        questions.forEach { question ->
            require(ID_PATTERN.matches(question.id)) { "Question IDs must use 1–64 letters, digits, underscores or hyphens." }
            require(questionIds.add(question.id)) { "Question IDs must be unique." }
            require(question.prompt.isNotBlank() && question.prompt.length <= 4_000) {
                "Each question prompt must contain 1–4,000 characters."
            }
            require(question.points in 1..100) { "Question points must be between 1 and 100." }
            when (question.type) {
                EdxQuestionType.SINGLE_CHOICE, EdxQuestionType.MULTIPLE_CHOICE -> {
                    require(question.options.size in 2..10) { "Choice questions need 2–10 options." }
                }
                EdxQuestionType.TRUE_FALSE -> {
                    require(
                        question.options.size == 2 &&
                            question.options[0].text.equals("True", ignoreCase = true) &&
                            question.options[1].text.equals("False", ignoreCase = true)
                    ) { "True/false questions must contain exactly True and False options in that order." }
                }
                EdxQuestionType.SHORT_ANSWER -> require(question.options.isEmpty()) {
                    "Short-answer questions cannot contain choice options."
                }
            }
            val optionIds = mutableSetOf<String>()
            question.options.forEach { option ->
                require(ID_PATTERN.matches(option.id) && optionIds.add(option.id)) {
                    "Option IDs must be valid and unique within their question."
                }
                require(option.text.isNotBlank() && option.text.length <= 500) {
                    "Each option must contain 1–500 characters."
                }
            }
        }
    }

    fun toJson(): String {
        validate()
        return FORMAT.encodeToString(this)
    }

    companion object {
        private const val MAX_QUESTIONS = 100
        private val ID_PATTERN = Regex("[A-Za-z0-9_-]{1,64}")
        private val FORMAT = Json {
            ignoreUnknownKeys = false
            explicitNulls = false
            encodeDefaults = true
            isLenient = false
        }

        fun fromJson(value: String): EdxExamDocument =
            FORMAT.decodeFromString<EdxExamDocument>(value).also { it.validate() }
    }
}
