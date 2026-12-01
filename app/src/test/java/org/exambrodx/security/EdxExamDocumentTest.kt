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

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDurationOutsideSupportedRange() {
        EdxExamDocument(title = "Timed", durationSeconds = 30).validate()
    }
}
