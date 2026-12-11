package org.exambrodx.platform

import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Offline verification for the ZSR exit gate.
 *
 * The proctor hands the student a short token that was derived from the
 * exam's zsrSecret (stored inside the .edx package) with HMAC-SHA256. The
 * student application recomputes the same token locally and compares it in
 * constant time; no network round-trip is involved. The Proctor Version will
 * generate these tokens from the same secret.
 */
object ZsrExitGate {
    private const val FALLBACK_SECRET = "exambrodx-default-zsr-secret-v1"
    private const val MESSAGE = "exambrodx-zsr-exit"
    private const val TOKEN_HEX_CHARS = 10

    fun expectedToken(zsrSecret: String): String {
        val secret = zsrSecret.ifBlank { FALLBACK_SECRET }
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(MESSAGE.toByteArray(Charsets.UTF_8))
            .take(TOKEN_HEX_CHARS / 2)
            .joinToString("") { "%02X".format(it) }
    }

    fun tokenMatches(zsrSecret: String, provided: String): Boolean {
        if (provided.isBlank()) return false
        val expected = expectedToken(zsrSecret)
        val given = provided.trim().uppercase(Locale.ROOT)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            given.toByteArray(Charsets.UTF_8)
        )
    }
}
