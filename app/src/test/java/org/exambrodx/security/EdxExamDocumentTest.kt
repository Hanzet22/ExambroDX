package org.exambrodx.security

import org.junit.Assert.assertEquals
import org.junit.Test

class EdxExamDocumentTest {
    @Test fun jsonRoundTripPreservesQuestionTypesAndUnicode() {
        val exam = EdxExamDocument(
            title = "Ujian Jaringan",
            description = "Praktik konfigurasi",
            instructions = "Pilih jawaban yang benar.",
            questions = listOf(
                EdxQuestion(
                    id = "q1",
                    prompt = "Apa fungsi DNS?",
                    type = EdxQuestionType.SINGLE_CHOICE,
                    options = listOf(EdxOption("a", "Resolusi nama"), EdxOption("b", "Routing"))
                ),
                EdxQuestion(
                    id = "q2",
                    prompt = "Jelaskan fungsi DHCP.",
                    type = EdxQuestionType.SHORT_ANSWER
                )
            )
        )
        assertEquals(exam, EdxExamDocument.fromJson(exam.toJson()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsExamWithoutQuestionsWhenStarting() {
        EdxExamDocument(title = "Draft").validate(allowDraft = false)
    }

    @Test
    fun jsonRoundTripPreservesZsrSecret() {
        val exam = EdxExamDocument(title = "Ujian ZSR", zsrSecret = "a1b2c3d4e5f6g7h8")
        assertEquals(exam, EdxExamDocument.fromJson(exam.toJson()))
        assertEquals("", EdxExamDocument.fromJson("{\"title\":\"Legacy\"}").zsrSecret)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTooShortZsrSecret() {
        EdxExamDocument(title = "Ujian", zsrSecret = "short").validate()
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZsrSecretWithIllegalCharacters() {
        EdxExamDocument(title = "Ujian", zsrSecret = "has space in the secret value here").validate()
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedTrueFalseOptions() {
        val question = EdxQuestion(
            id = "tf",
            prompt = "Is this a test?",
            type = EdxQuestionType.TRUE_FALSE,
            options = listOf(
                EdxOption("true", "True"),
                EdxOption("false", "False"),
                EdxOption("maybe", "Maybe")
            )
        )
        EdxExamDocument(title = "Test", questions = listOf(question)).validate(allowDraft = false)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDurationOutsideSupportedRange() {
        EdxExamDocument(title = "Timed", durationSeconds = 30).validate()
    }

    @Test
    fun jsonRoundTripPreservesAnswerKeyAndExplanation() {
        val exam = EdxExamDocument(
            title = "Ujian Berkunci",
            questions = listOf(
                EdxQuestion(
                    id = "q1",
                    prompt = "2 + 2 = ?",
                    type = EdxQuestionType.SINGLE_CHOICE,
                    options = listOf(EdxOption("o1", "3"), EdxOption("o2", "4")),
                    answerKey = listOf("o2"),
                    explanation = "Penjumlahan dasar."
                ),
                EdxQuestion(
                    id = "q2",
                    prompt = "Sebutkan salah satu jaringan komputer.",
                    type = EdxQuestionType.SHORT_ANSWER,
                    answerKey = listOf("LAN", "WAN")
                )
            )
        )
        assertEquals(exam, EdxExamDocument.fromJson(exam.toJson()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAnswerKeyReferencingMissingOption() {
        val question = EdxQuestion(
            id = "q1",
            prompt = "Pick one",
            type = EdxQuestionType.SINGLE_CHOICE,
            options = listOf(EdxOption("o1", "A"), EdxOption("o2", "B")),
            answerKey = listOf("o9")
        )
        EdxExamDocument(title = "Test", questions = listOf(question)).validate(allowDraft = false)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSingleAnswerQuestionWithMultipleKeys() {
        val question = EdxQuestion(
            id = "q1",
            prompt = "Pick one",
            type = EdxQuestionType.SINGLE_CHOICE,
            options = listOf(EdxOption("o1", "A"), EdxOption("o2", "B")),
            answerKey = listOf("o1", "o2")
        )
        EdxExamDocument(title = "Test", questions = listOf(question)).validate(allowDraft = false)
    }

    @Test
    fun acceptsMultipleChoiceAnswerKey() {
        val question = EdxQuestion(
            id = "q1",
            prompt = "Pick all that apply",
            type = EdxQuestionType.MULTIPLE_CHOICE,
            options = listOf(EdxOption("o1", "A"), EdxOption("o2", "B"), EdxOption("o3", "C")),
            answerKey = listOf("o1", "o3")
        )
        EdxExamDocument(title = "Test", questions = listOf(question)).validate(allowDraft = false)
    }
}
