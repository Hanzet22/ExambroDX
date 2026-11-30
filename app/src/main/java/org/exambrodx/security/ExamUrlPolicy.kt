package org.exambrodx.security

import java.net.URI
import java.util.Locale

data class ExamOrigin(val host: String, val port: Int)

object ExamUrlPolicy {
    fun parseInitialUrl(raw: String): Pair<URI, ExamOrigin>? {
        val uri = parseHttpsUri(raw) ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        val port = if (uri.port == -1) 443 else uri.port
        return uri to ExamOrigin(host, port)
    }

    fun allowsMainFrameNavigation(raw: String, origin: ExamOrigin): Boolean {
        val uri = parseHttpsUri(raw) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val port = if (uri.port == -1) 443 else uri.port
        return host == origin.host && port == origin.port
    }

    private fun parseHttpsUri(raw: String): URI? {
        if (raw.isBlank()) return null
        return try {
            val uri = URI(raw.trim()).normalize()
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.rawUserInfo != null || uri.host.isNullOrBlank()) return null
            if (uri.port != -1 && uri.port != 443) return null
            uri
        } catch (_: Exception) {
            null
        }
    }
}
