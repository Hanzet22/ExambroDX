package org.exambrodx.security

import java.net.URI
import java.util.Locale

data class ExamOrigin(val host: String, val port: Int)

object ExamUrlPolicy {
    fun parseInitialUrl(raw: String): Pair<URI, ExamOrigin>? {
        val uri = parseHttpsUri(raw) ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (!isValidAsciiDnsHost(host)) return null
        val port = if (uri.port == -1) 443 else uri.port
        return uri to ExamOrigin(host, port)
    }

    fun parseAllowedHost(raw: String): String? {
        val candidate = raw.trim()
        if (candidate.isEmpty() || candidate.any { it in "/:@?#*" }) return null
        return try {
            val uri = URI("https://$candidate")
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.rawUserInfo != null || uri.port != -1) return null
            if (uri.rawPath.isNotEmpty() || uri.rawQuery != null || uri.rawFragment != null) return null
            val host = uri.host?.lowercase(Locale.ROOT) ?: return null
            if (!isValidAsciiDnsHost(host)) return null
            host
        } catch (_: Exception) {
            null
        }
    }

    fun allowsMainFrameNavigation(raw: String, allowedHosts: Set<String>): Boolean {
        val uri = parseHttpsUri(raw) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return allowedHosts
            .asSequence()
            .mapNotNull(::parseAllowedHost)
            .any { it == host }
    }

    private fun isValidAsciiDnsHost(host: String): Boolean {
        if (host.isEmpty() || host.length > 253 || host.startsWith(".") ||
            host.endsWith(".") || ".." in host || host.startsWith("[") || host.endsWith("]")) {
            return false
        }
        return host.split(".").all { label ->
            label.isNotEmpty() && label.length <= 63 &&
                label.first().isLetterOrDigit() && label.last().isLetterOrDigit() &&
                label.all { character ->
                    character in 'a'..'z' || character in '0'..'9' || character == '-'
                }
        }
    }

    private fun parseHttpsUri(raw: String): URI? {
        if (raw.isBlank()) return null
        return try {
            val uri = URI(raw.trim()).normalize()
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.rawUserInfo != null || uri.host.isNullOrBlank()) return null
            if (uri.port != -1 && uri.port != 443) return null
            if (uri.host.endsWith('.')) return null
            uri
        } catch (_: Exception) {
            null
        }
    }
}
