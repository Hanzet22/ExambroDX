package org.exambrodx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.exambrodx.security.EdxQuestionType

class CommunityExamJsonTest {
    @Test fun mapsExamPracticeShapeWithAnswerIndexAndExplanation() {
        val json = """
            {
              "exam": {"name": "Ujian Basis Data", "matkul": "Basis Data", "semester": 3, "prodi": "TI"},
              "questions": [
                {
                  "id": 1,
                  "question": "Apa singkatan SQL?",
                  "options": ["Structured Query Language", "Simple Query Layer"],
                  "answer": 0,
                  "explanation": "SQL adalah Structured Query Language."
                },
                {
                  "id": 2,
                  "question": "PRIMARY KEY boleh bernilai NULL.",
                  "options": ["True", "False"],
                  "answer": 1
                }
              ]
            }
        """.trimIndent()
        val mapped = CommunityExamJson.parse(json)
        assertEquals("Ujian Basis Data", mapped.title)
        assertTrue(mapped.description.contains("Basis Data"))
        assertEquals(2, mapped.questions.size)
        val first = mapped.questions[0]
        assertEquals("q_1", first.id)
        assertEquals(EdxQuestionType.SINGLE_CHOICE, first.type)
        assertEquals(listOf("o1"), first.answerKey)
        assertEquals("SQL adalah Structured Query Language.", first.explanation)
        val second = mapped.questions[1]
        assertEquals(EdxQuestionType.TRUE_FALSE, second.type)
        assertEquals(listOf("false"), second.answerKey)
    }

    @Test fun mapsMultipleAnswersAsMultipleChoiceKey() {
        val json = """
            {
              "exam": {"name": "Ujian Ganda"},
              "questions": [
                {
                  "id": "multi-1",
                  "question": "Pilih semua bilangan prima.",
                  "options": ["2", "3", "4"],
                  "answer": [0, 1]
                }
              ]
            }
        """.trimIndent()
        val mapped = CommunityExamJson.parse(json)
        val question = mapped.questions.single()
        assertEquals(EdxQuestionType.MULTIPLE_CHOICE, question.type)
        assertEquals(setOf("o1", "o2"), question.answerKey.toSet())
    }

    @Test fun mapsOptionlessQuestionToShortAnswerWithAcceptedText() {
        val json = """
            {
              "exam": {"name": "Ujian Isian"},
              "questions": [
                {"id": 7, "question": "Ibu kota Indonesia?", "answer": "Jakarta"}
              ]
            }
        """.trimIndent()
        val mapped = CommunityExamJson.parse(json)
        val question = mapped.questions.single()
        assertEquals(EdxQuestionType.SHORT_ANSWER, question.type)
        assertEquals(listOf("Jakarta"), question.answerKey)
    }

    @Test fun sanitizesDuplicateAndUnsafeIds() {
        val json = """
            {
              "exam": {"name": "Ujian ID"},
              "questions": [
                {"id": "a/b", "question": "Soal satu.", "options": ["A", "B"], "answer": 0},
                {"id": "a/b", "question": "Soal dua.", "options": ["A", "B"], "answer": 1},
                {"question": "Soal tiga.", "options": ["A", "B"], "answer": 0}
              ]
            }
        """.trimIndent()
        val ids = CommunityExamJson.parse(json).questions.map { it.id }
        assertEquals(listOf("q_a_b", "q_a_b_2", "q_3"), ids)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAnswerIndexOutsideOptions() {
        val json = """
            {
              "exam": {"name": "Ujian Rusak"},
              "questions": [
                {"id": 1, "question": "Soal rusak.", "options": ["A", "B"], "answer": 5}
              ]
            }
        """.trimIndent()
        CommunityExamJson.parse(json)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsQuestionWithoutAnswerIndex() {
        val json = """
            {
              "exam": {"name": "Ujian Rusak"},
              "questions": [
                {"id": 1, "question": "Soal rusak.", "options": ["A", "B"]}
              ]
            }
        """.trimIndent()
        CommunityExamJson.parse(json)
    }
}
