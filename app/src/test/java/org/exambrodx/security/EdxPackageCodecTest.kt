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


    @Test fun preservesUnicodeAndEscapedManifestText() {
        val exam = sampleExam().copy(
            title = "Exam \"A\" — 网络",
            description = "Line one\\nLine two"
        )
        val bytes = EdxPackageCodec.create(exam, password)
        val decoded = EdxPackageCodec.inspect(bytes, password)
        assertEquals(exam.title, decoded.title)
        assertEquals(exam.description, decoded.exam.description)
    }

    @Test fun usesFreshSaltAndNonceForEveryPackage() {
        val first = EdxPackageCodec.create(sampleExam(), password)
        val second = EdxPackageCodec.create(sampleExam(), password)
        assertTrue(!first.contentEquals(second))
        assertTrue(!first.copyOfRange(8, 36).contentEquals(second.copyOfRange(8, 36)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTruncatedPackageHeader() {
        EdxPackageCodec.inspect(ByteArray(20), password)
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesToCreateAnEmptyExamPackage() {
        EdxPackageCodec.create(EdxExamDocument(title = "Empty exam"), password)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPasswordsShorterThanCreationPolicy() {
        val bytes = EdxPackageCodec.create(sampleExam(), password)
        EdxPackageCodec.inspect(bytes, "short".toCharArray())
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

    @Test fun writesVersionTwoManifestAndPreservesAnswerKey() {
        val exam = sampleExam().copy(
            questions = listOf(
                sampleExam().questions.first().copy(
                    answerKey = listOf("a"),
                    explanation = "DNS translates names to addresses."
                )
            )
        )
        val bytes = EdxPackageCodec.create(exam, password)
        val info = EdxPackageCodec.inspect(bytes, password)
        assertTrue(info.manifestJson.contains("\"version\":2"))
        assertEquals(listOf("a"), info.exam.questions.first().answerKey)
        assertEquals("DNS translates names to addresses.", info.exam.questions.first().explanation)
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

    @Test
    fun passwordNormalizationIsStableAcrossUnicodeForms() {
        val decomposed = "Cafe\u0301 secure exam phrase".toCharArray()
        val composed = "Café secure exam phrase".toCharArray()
        val bytes = EdxPackageCodec.create(sampleExam(), decomposed)
        assertEquals("Midterm Exam", EdxPackageCodec.inspect(bytes, composed).title)
    }

    @Test(expected = SecurityException::class)
    fun rejectsHeaderTampering() {
        val bytes = EdxPackageCodec.create(sampleExam(), password)
        bytes[8] = (bytes[8].toInt() xor 0x01).toByte()
        EdxPackageCodec.inspect(bytes, password)
    }

    @Test
    fun manifestRoundTripPreservesEscapedTitleAndDescription() {
        val exam = sampleExam().copy(
            title = "Ujian \"Jaringan\" \\ Riau",
            description = "Baris pertama\nBaris kedua"
        )
        val bytes = EdxPackageCodec.create(exam, password)
        val imported = EdxPackageCodec.inspect(bytes, password).exam
        assertEquals(exam.title, imported.title)
        assertEquals(exam.description, imported.description)
    }

    @Test
    fun roundTripsEveryQuestionTypeAndTimedInstructions() {
        val exam = EdxExamDocument(
            title = "Comprehensive Assessment",
            description = "Local package compatibility test",
            instructions = "Read each question carefully.",
            durationSeconds = 3_600,
            questions = listOf(
                EdxQuestion(
                    id = "single",
                    prompt = "Choose one.",
                    type = EdxQuestionType.SINGLE_CHOICE,
                    options = listOf(EdxOption("a", "A"), EdxOption("b", "B"))
                ),
                EdxQuestion(
                    id = "multiple",
                    prompt = "Choose all that apply.",
                    type = EdxQuestionType.MULTIPLE_CHOICE,
                    options = listOf(EdxOption("a", "A"), EdxOption("b", "B"), EdxOption("c", "C")),
                    required = false,
                    points = 7
                ),
                EdxQuestion(
                    id = "boolean",
                    prompt = "This statement is true.",
                    type = EdxQuestionType.TRUE_FALSE,
                    options = listOf(EdxOption("true", "True"), EdxOption("false", "False"))
                ),
                EdxQuestion(
                    id = "short",
                    prompt = "Explain your answer.",
                    type = EdxQuestionType.SHORT_ANSWER
                )
            )
        )
        val imported = EdxPackageCodec.inspect(EdxPackageCodec.create(exam, password), password).exam
        assertEquals(exam, imported)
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
