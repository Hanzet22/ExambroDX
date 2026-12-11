package org.exambrodx

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.exambrodx.security.EdxOption
import org.exambrodx.security.EdxQuestion
import org.exambrodx.security.EdxQuestionType

/**
 * Maps community exam JSON files (the exam-practice shape used across the
 * Exambro ecosystem) onto the ExambroDX question model. Community files are
 * plaintext with readable answer keys, so the mapper converts their answer
 * index into an encrypted-package answer key and never widens the model.
 */
object CommunityExamJson {
    private const val MAX_QUESTIONS = 100
    private const val MAX_OPTIONS = 10
    private const val MAX_ANSWER_KEY_ENTRIES = 20
    private const val MAX_PROMPT_CHARS = 4_000
    private const val MAX_OPTION_CHARS = 500
    private const val MAX_EXPLANATION_CHARS = 2_000
    private const val MAX_TITLE_CHARS = 120
    private const val MAX_DESCRIPTION_CHARS = 2_000
    private const val MAX_ID_CHARS = 60
    private val ID_CLEANUP = Regex("[^A-Za-z0-9_-]")

    data class MappedExam(
        val title: String,
        val description: String,
        val questions: List<EdxQuestion>
    )

    fun parse(text: String): MappedExam {
        val root = Json.parseToJsonElement(text).jsonObjectOrNull()
            ?: error("The JSON exam must be a JSON object.")
        val examObject = root["exam"]?.jsonObjectOrNull()
        val title = (examObject?.stringOf("name").orEmpty().trim().ifBlank { "Imported exam" })
            .take(MAX_TITLE_CHARS)
        val description = listOf("matkul", "semester", "prodi")
            .mapNotNull { field -> examObject?.stringOf(field)?.trim()?.takeIf(String::isNotBlank) }
            .joinToString(" \u2014 ")
            .take(MAX_DESCRIPTION_CHARS)
        val entries = root["questions"]?.jsonArrayOrNull()
            ?: error("The JSON exam has no questions array.")
        require(entries.isNotEmpty()) { "The JSON exam has no questions." }
        require(entries.size <= MAX_QUESTIONS) {
            "The JSON exam exceeds the $MAX_QUESTIONS-question limit."
        }
        val usedIds = mutableSetOf<String>()
        val questions = entries.mapIndexed { index, element -> mapQuestion(index, element, usedIds) }
        return MappedExam(title, description, questions)
    }

    private fun mapQuestion(index: Int, element: JsonElement, usedIds: MutableSet<String>): EdxQuestion {
        val entry = element.jsonObjectOrNull()
            ?: error("Question ${index + 1} is not a JSON object.")
        val prompt = entry.stringOf("question").orEmpty().trim()
        require(prompt.isNotBlank()) { "Question ${index + 1} has no prompt text." }
        val optionTexts = entry["options"]?.jsonArrayOrNull().orEmpty()
            .mapNotNull(::scalarText)
            .map(String::trim)
            .filter(String::isNotBlank)
            .take(MAX_OPTIONS)
        val answer = entry["answer"]
        val answerText = answerScalarText(answer)
        var answerIndexes = answerIndexValues(answer)
        if (answerIndexes.isEmpty() && !answerText.isNullOrBlank() && optionTexts.isNotEmpty()) {
            val matchedIndex = optionTexts.indexOfFirst { it.equals(answerText.trim(), ignoreCase = true) }
            if (matchedIndex >= 0) answerIndexes = listOf(matchedIndex)
        }
        val isTrueFalse = optionTexts.size == 2 &&
            optionTexts[0].equals("True", ignoreCase = true) &&
            optionTexts[1].equals("False", ignoreCase = true)
        val type = when {
            isTrueFalse -> EdxQuestionType.TRUE_FALSE
            optionTexts.isNotEmpty() && answerIndexes.size > 1 -> EdxQuestionType.MULTIPLE_CHOICE
            optionTexts.isNotEmpty() -> EdxQuestionType.SINGLE_CHOICE
            else -> EdxQuestionType.SHORT_ANSWER
        }
        val options = when (type) {
            EdxQuestionType.TRUE_FALSE -> listOf(EdxOption("true", "True"), EdxOption("false", "False"))
            EdxQuestionType.SHORT_ANSWER -> emptyList()
            else -> optionTexts.mapIndexed { optionIndex, text -> EdxOption("o${optionIndex + 1}", text.take(MAX_OPTION_CHARS)) }
        }
        val answerKey = when (type) {
            EdxQuestionType.TRUE_FALSE, EdxQuestionType.SINGLE_CHOICE, EdxQuestionType.MULTIPLE_CHOICE -> {
                require(answerIndexes.isNotEmpty()) { "Question ${index + 1} has no answer key." }
                require(answerIndexes.all { it in optionTexts.indices }) {
                    "Question ${index + 1} references an answer index outside its options."
                }
                answerIndexes.map { optionIndex -> options[optionIndex].id }
            }
            EdxQuestionType.SHORT_ANSWER ->
                listOfNotNull(answerText?.trim()?.takeIf(String::isNotBlank)?.take(MAX_OPTION_CHARS))
                    .take(MAX_ANSWER_KEY_ENTRIES)
        }
        return EdxQuestion(
            id = uniqueQuestionId(index, entry.stringOf("id"), usedIds),
            prompt = prompt.take(MAX_PROMPT_CHARS),
            type = type,
            options = options,
            required = true,
            points = 1,
            answerKey = answerKey,
            explanation = entry.stringOf("explanation").orEmpty().trim().take(MAX_EXPLANATION_CHARS)
        )
    }

    private fun uniqueQuestionId(index: Int, rawId: String?, usedIds: MutableSet<String>): String {
        val base = ID_CLEANUP.replace(rawId.orEmpty().trim(), "_")
            .trim('_')
            .take(MAX_ID_CHARS)
            .ifBlank { (index + 1).toString() }
        var candidate = "q_$base"
        var attempt = 2
        while (!usedIds.add(candidate)) {
            candidate = "q_${base}_$attempt"
            attempt++
        }
        return candidate.take(64)
    }

    private fun answerIndexValues(answer: JsonElement?): List<Int> {
        val values = when {
            answer == null -> emptyList()
            answer is JsonArray -> answer.mapNotNull(::scalarText).mapNotNull(String::toIntOrNull)
            else -> listOfNotNull(scalarText(answer)).mapNotNull(String::toIntOrNull)
        }
        return values.distinct()
    }

    private fun answerScalarText(answer: JsonElement?): String? {
        if (answer == null || answer.jsonArrayOrNull() != null) return null
        return scalarText(answer)
    }

    private fun scalarText(element: JsonElement): String? {
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.content
    }

    private fun JsonObject.stringOf(key: String): String? = (this[key] as? JsonPrimitive)?.content

    private fun JsonElement.jsonObjectOrNull(): JsonObject? = this as? JsonObject

    private fun JsonElement.jsonArrayOrNull(): JsonArray? = this as? JsonArray
}
