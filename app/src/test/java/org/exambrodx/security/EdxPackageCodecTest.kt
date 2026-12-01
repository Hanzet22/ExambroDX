package org.exambrodx.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdxPackageCodecTest {
    @Test fun createsAndInspectsEncryptedPackage() {
        val password = "correct horse battery staple".toCharArray()
        val bytes = EdxPackageCodec.create("Midterm Exam", "Network fundamentals", password)
        assertTrue(bytes.size > 36)
        assertEquals("EDXPKG01", String(bytes.copyOfRange(0, 8), Charsets.US_ASCII))
        val info = EdxPackageCodec.inspect(bytes, password)
        assertEquals("Midterm Exam", info.title)
        assertTrue(info.manifestJson.contains("\"encryption\":\"AES-256-GCM\""))
    }

    @Test(expected = SecurityException::class)
    fun rejectsWrongPassword() {
        val bytes = EdxPackageCodec.create("Midterm Exam", "", "correct horse battery staple".toCharArray())
        EdxPackageCodec.inspect(bytes, "different password entirely".toCharArray())
    }

    @Test(expected = SecurityException::class)
    fun rejectsModifiedCiphertext() {
        val bytes = EdxPackageCodec.create("Midterm Exam", "", "correct horse battery staple".toCharArray())
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
        EdxPackageCodec.inspect(bytes, "correct horse battery staple".toCharArray())
    }
}
