package org.exambrodx.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import java.text.Normalizer
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.int

/**
 * EDXPKG01 container:
 * magic[8] || salt[16] || nonce[12] || AES-256-GCM ciphertext+tag.
 * The encrypted plaintext is a ZIP package containing manifest.json and exam/questions.json.
 */
object EdxPackageCodec {
    private val MAGIC = "EDXPKG01".toByteArray(StandardCharsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val TAG_BYTES = TAG_BITS / 8
    private const val HEADER_BYTES = 8 + 16 + 12
    private const val KEY_BITS = 256
    private const val PBKDF2_ITERATIONS = 600_000
    private const val MAX_PACKAGE_BYTES = 64 * 1024 * 1024
    private const val MAX_ENTRY_BYTES = 2 * 1024 * 1024
    private const val MAX_ENTRIES = 64
    private val random = SecureRandom()

    data class PackageInfo(
        val manifestJson: String,
        val title: String,
        val exam: EdxExamDocument
    )

    fun create(exam: EdxExamDocument, password: CharArray): ByteArray {
        require(password.size >= 12) { "Password must contain at least 12 characters." }
        exam.validate(allowDraft = false)
        val normalizedExam = exam.copy(title = exam.title.trim(), description = exam.description.trim())
        val safeTitle = normalizedExam.title
        val manifest = """{"format":"edx","version":1,"title":"${jsonEscape(safeTitle)}","description":"${jsonEscape(exam.description.trim())}","encryption":"AES-256-GCM","createdAt":"${java.time.Instant.now()}"}"""
        val plainZip = ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifest.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("exam/questions.json"))
                zip.write(normalizedExam.toJson().toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            output.toByteArray()
        }
        val maximumPlaintextBytes = MAX_PACKAGE_BYTES - MAGIC.size - SALT_BYTES - NONCE_BYTES - (TAG_BITS / 8)
        require(plainZip.size <= maximumPlaintextBytes) { "Package exceeds the size limit." }

        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
            val header = ByteBuffer.allocate(MAGIC.size + SALT_BYTES + NONCE_BYTES)
                .put(MAGIC).put(salt).put(nonce).array()
            cipher.updateAAD(header)
            val encrypted = cipher.doFinal(plainZip)
            ByteBuffer.allocate(header.size + encrypted.size).put(header).put(encrypted).array()
        } finally {
            plainZip.fill(0)
        }
    }

    fun inspect(packageBytes: ByteArray, password: CharArray): PackageInfo {
        require(packageBytes.size in (MAGIC.size + SALT_BYTES + NONCE_BYTES + 16)..MAX_PACKAGE_BYTES) {
            "Invalid or oversized EDX package."
        }
        val input = ByteBuffer.wrap(packageBytes)
        val magic = ByteArray(MAGIC.size).also(input::get)
        require(magic.contentEquals(MAGIC)) { "Not a supported .edx package." }
        val salt = ByteArray(SALT_BYTES).also(input::get)
        val nonce = ByteArray(NONCE_BYTES).also(input::get)
        val encrypted = ByteArray(input.remaining()).also(input::get)
        val key = deriveKey(password, salt)
        val plainZip = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
            val header = ByteBuffer.allocate(MAGIC.size + SALT_BYTES + NONCE_BYTES)
                .put(MAGIC).put(salt).put(nonce).array()
            cipher.updateAAD(header)
            cipher.doFinal(encrypted)
        } catch (_: AEADBadTagException) {
            throw SecurityException("Password is incorrect or the .edx file was modified.")
        } finally {
            encrypted.fill(0)
        }

        try {
            var manifest: String? = null
            var questionsJson: String? = null
            var entryCount = 0
            var totalEntryBytes = 0
            ZipInputStream(ByteArrayInputStream(plainZip)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    require(entryCount <= MAX_ENTRIES) { "Package contains too many entries." }
                    val name = entry.name
                    require(!entry.isDirectory && !name.startsWith("/") && !name.contains("\\") &&
                        name.split("/").none { it == ".." || it.isEmpty() }) {
                        "Package contains an unsafe entry path."
                    }
                    if (!entry.isDirectory) {
                        val content = readBounded(zip, MAX_ENTRY_BYTES)
                        totalEntryBytes += content.size
                        require(totalEntryBytes <= 8 * 1024 * 1024) { "Package expands beyond the total content limit." }
                        when (name) {
                            "manifest.json" -> {
                                require(manifest == null) { "Package contains duplicate manifests." }
                                manifest = String(content, StandardCharsets.UTF_8)
                            }
                            "exam/questions.json" -> {
                                require(questionsJson == null) { "Package contains duplicate question documents." }
                                questionsJson = String(content, StandardCharsets.UTF_8)
                            }
                            else -> throw IllegalArgumentException("Package contains an unsupported entry: $name")
                        }
                        content.fill(0)
                    }
                    zip.closeEntry()
                }
            }
            val manifestText = requireNotNull(manifest) { "Package manifest is missing." }
            val manifestObject = Json.parseToJsonElement(manifestText).jsonObject
            require(manifestObject.keys == setOf(
                "format", "version", "title", "description", "encryption", "createdAt"
            )) { "Manifest contains missing or unsupported fields." }
            require(
                manifestObject["format"]?.jsonPrimitive?.content == "edx" &&
                    manifestObject["version"]?.jsonPrimitive?.int == 1 &&
                    manifestObject["encryption"]?.jsonPrimitive?.content == "AES-256-GCM"
            ) { "Unsupported EDX manifest version." }
            val title = manifestObject["title"]?.jsonPrimitive?.content.orEmpty()
            require(title.isNotBlank()) { "Manifest title is missing." }
            val description = manifestObject["description"]?.jsonPrimitive?.content.orEmpty()
            val examJson = requireNotNull(questionsJson) { "Exam question document is missing." }
            val exam = EdxExamDocument.fromJson(examJson)
            exam.validate(allowDraft = false)
            require(exam.title == title && exam.description == description) {
                "Manifest and question document metadata do not match."
            }
            return PackageInfo(manifestText, title, exam)
        } finally {
            plainZip.fill(0)
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        // Define password octets explicitly so independent implementations agree on UTF-8 NFC.
        val normalized = Normalizer.normalize(String(password), Normalizer.Form.NFC)
        val passwordBytes = normalized.toByteArray(StandardCharsets.UTF_8)
        val blockInput = ByteBuffer.allocate(salt.size + 4).put(salt).putInt(1).array()
        var u = ByteArray(0)
        val accumulator = ByteArray(32)
        try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
            u = mac.doFinal(blockInput)
            System.arraycopy(u, 0, accumulator, 0, accumulator.size)
            repeat(PBKDF2_ITERATIONS - 1) {
                val next = mac.doFinal(u)
                u.fill(0)
                u = next
                for (index in accumulator.indices) {
                    accumulator[index] = (accumulator[index].toInt() xor u[index].toInt()).toByte()
                }
            }
            return SecretKeySpec(accumulator.copyOf(KEY_BITS / 8), "AES")
        } finally {
            passwordBytes.fill(0)
            blockInput.fill(0)
            u.fill(0)
            accumulator.fill(0)
        }
    }

    private fun readBounded(input: java.io.InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        try {
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= limit) { "Package entry exceeds the size limit." }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        } finally {
            buffer.fill(0)
            output.reset()
        }
    }

    private fun jsonEscape(value: String): String = buildString {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
    }

    private fun jsonUnescape(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val current = value[index++]
            if (current != '\\') {
                append(current)
                continue
            }
            require(index < value.length) { "Invalid JSON escape in manifest title." }
            when (val escaped = value[index++]) {
                '"', '\\', '/' -> append(escaped)
                'b' -> append('\b')
                'f' -> append('\u000C')
                'n' -> append('\n')
                'r' -> append('\r')
                't' -> append('\t')
                'u' -> {
                    require(index + 4 <= value.length) { "Invalid Unicode escape in manifest title." }
                    val code = value.substring(index, index + 4).toIntOrNull(16)
                        ?: error("Invalid Unicode escape in manifest title.")
                    append(code.toChar())
                    index += 4
                }
                else -> error("Unsupported JSON escape in manifest title.")
            }
        }
    }
}
