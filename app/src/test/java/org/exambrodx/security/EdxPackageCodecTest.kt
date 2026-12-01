package org.exambrodx.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdxPackageCodecTest {
    private val password = "correct horse battery staple".toCharArray()

    @Test fun createsAndInspectsEncryptedQuestionPackage() {
        val exam = sampleExam()
        val bytes = EdxPackageCodec.create(exam, password)
        assertTrue(bytes.size > 36)
        assertEquals("EDXPKG01", String(bytes.copyOfRange(0, 8), Charsets.US_ASCII))
        val info = EdxPackageCodec.inspect(bytes, password)
        assertEquals("Midterm Exam", info.title)
        assertEquals(2, info.exam.questions.size)
        assertEquals("Which protocol resolves domain names?", info.exam.questions.first().prompt)
        assertTrue(info.manifestJson.contains("\"encryption\":\"AES-256-GCM\""))
    }

    @Test(expected = SecurityException::class)
    fun rejectsWrongPassword() {
        val bytes = EdxPackageCodec.create(sampleExam(), password)
        EdxPackageCodec.inspect(bytes, "different password entirely".toCharArray())
    }

    @Test(expected = SecurityException::class)
    fun rejectsModifiedCiphertext() {
        val bytes = EdxPackageCodec.create(sampleExam(), password)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
        EdxPackageCodec.inspect(bytes, password)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicateQuestionIds() {
        sampleExam().copy(questions = listOf(sampleExam().questions.first(), sampleExam().questions.first())).validate()
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsChoiceQuestionWithTooFewOptions() {
        sampleExam().copy(questions = listOf(
            sampleExam().questions.first().copy(options = listOf(EdxOption("only", "One")))
        )).validate(allowDraft = false)
    }

    private fun sampleExam() = EdxExamDocument(
        title = "Midterm Exam",
        description = "Network fundamentals",
        instructions = "Choose the best answer.",
        questions = listOf(
            EdxQuestion(
                id = "dns-01",
                prompt = "Which protocol resolves domain names?",
                type = EdxQuestionType.SINGLE_CHOICE,
                options = listOf(
                    EdxOption("a", "DNS"),
                    EdxOption("b", "DHCP"),
                    EdxOption("c", "ARP")
                )
            ),
            EdxQuestion(
                id = "tcp-02",
                prompt = "TCP provides connection-oriented transport.",
                type = EdxQuestionType.TRUE_FALSE,
                options = listOf(
                    EdxOption("true", "True"),
                    EdxOption("false", "False")
                )
            )
        )
    )
}
