package org.exambrodx.security

import java.net.URI
import java.util.Locale

data class ExamOrigin(val host: String, val port: Int)

object ExamUrlPolicy {
    fun parseInitialUrl(raw: String): Pair<URI, ExamOrigin>? {
        val input = raw.trim()
        if (input.isEmpty() || input.any(Char::isWhitespace) || '\\' in input) return null
        val authority = rawAuthority(input) ?: return null
        // Keep the Kotlin fallback conservative: non-ASCII and percent-encoded
        // authorities are handled only by the native WHATWG-compatible parser.
        if (!authority.isAscii() || '%' in authority || '@' in authority) return null

        return try {
            val uri = URI(input).normalize()
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.rawUserInfo != null || uri.host.isNullOrBlank()) return null
            if (uri.port != -1 && uri.port != 443) return null
            val host = uri.host.lowercase(Locale.ROOT)
            if (!isValidDomain(host)) return null
            uri to ExamOrigin(host, if (uri.port == -1) 443 else uri.port)
        } catch (_: Exception) {
            null
        }
    }

    fun parseAllowedHost(raw: String): String? {
        val candidate = raw.trim()
        if (
            candidate.isEmpty() ||
            candidate.any(Char::isWhitespace) ||
            !candidate.isAscii() ||
            candidate.any { it in "/:@?#*[]%\\" } ||
            candidate.endsWith(".")
        ) return null

        return try {
            val uri = URI("https://$candidate")
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.rawUserInfo != null || uri.port != -1) return null
            if (uri.rawPath.isNotEmpty() || uri.rawQuery != null || uri.rawFragment != null) return null
            val host = uri.host?.lowercase(Locale.ROOT) ?: return null
            if (!isValidDomain(host)) return null
            host
        } catch (_: Exception) {
            null
        }
    }

    fun allowsMainFrameNavigation(raw: String, allowedHosts: Set<String>): Boolean {
        val parsed = parseInitialUrl(raw) ?: return false
        val allowed = allowedHosts.mapNotNull(::parseAllowedHost).toSet()
        return parsed.second.host in allowed
    }

    fun blocksMainFrameNavigation(raw: String, blockedHosts: Set<String>): Boolean {
        val parsed = parseInitialUrl(raw) ?: return false
        val blocked = blockedHosts.mapNotNull(::parseAllowedHost).toSet()
        return parsed.second.host in blocked
    }

    fun allowsSessionOrigin(raw: String, pinnedHost: String): Boolean {
        val pinned = parseAllowedHost(pinnedHost) ?: return false
        return parseInitialUrl(raw)?.second?.host == pinned
    }

    private fun rawAuthority(raw: String): String? {
        val separator = raw.indexOf("://")
        if (separator <= 0) return null
        val afterScheme = raw.substring(separator + 3)
        if (afterScheme.isEmpty()) return null
        return afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            .takeIf { it.isNotBlank() }
    }

    private fun String.isAscii(): Boolean = all { it.code in 0x21..0x7e }

    private fun isValidDomain(host: String): Boolean {
        if (host.isEmpty() || host.length > 253 || host.startsWith('.') ||
            host.endsWith('.') || host.contains("..") || host.startsWith('[') ||
            host.endsWith(']')) return false

        val labels = host.split('.')
        if (labels.any { label ->
                label.isEmpty() || label.length > 63 ||
                    !label.first().isLetterOrDigit() ||
                    !label.last().isLetterOrDigit() ||
                    !label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
            }) return false

        // WHATWG treats a numeric final label as an IPv4 candidate, including
        // decimal and hexadecimal integer forms. Reject it in the fallback too.
        val finalLabel = labels.last()
        if (finalLabel.matches(Regex("(?i)(0x[0-9a-f]*|[0-9]+)"))) return false
        return true
    }
}
