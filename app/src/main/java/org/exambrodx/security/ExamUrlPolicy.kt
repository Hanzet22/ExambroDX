package org.exambrodx.security

import java.net.IDN
import java.net.URI
import java.util.Locale

data class ExamOrigin(val host: String, val port: Int)

object ExamUrlPolicy {
    fun parseInitialUrl(raw: String): Pair<URI, ExamOrigin>? {
        val uri = parseHttpsUri(raw) ?: return null
        val host = canonicalHost(uri.rawAuthority, uri.port) ?: return null
        val port = if (uri.port == -1) 443 else uri.port
        return uri to ExamOrigin(host, port)
    }

    fun parseAllowedHost(raw: String): String? {
        val candidate = raw.trim()
        if (
            candidate.isEmpty() ||
            candidate.any { it.isWhitespace() || it == '\\' } ||
            candidate.any { it in "/:@?#*[]" } ||
            candidate.endsWith(".")
        ) return null

        return try {
            val uri = URI("https://$candidate")
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.rawUserInfo != null || uri.port != -1) return null
            if (uri.rawPath.isNotEmpty() || uri.rawQuery != null || uri.rawFragment != null) return null
            canonicalHost(uri.rawAuthority, uri.port)
        } catch (_: Exception) {
            null
        }
    }

    fun allowsMainFrameNavigation(raw: String, allowedHosts: Set<String>): Boolean {
        val parsed = parseInitialUrl(raw) ?: return false
        return parsed.second.host in allowedHosts
    }

    private fun parseHttpsUri(raw: String): URI? {
        val input = raw.trim()
        if (input.isEmpty() || input.any { it.isWhitespace() || it == '\\' }) return null
        return try {
            val uri = URI(input).normalize()
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.rawUserInfo != null || uri.rawAuthority.isNullOrBlank()) return null
            if (uri.port != -1 && uri.port != 443) return null
            uri
        } catch (_: Exception) {
            null
        }
    }

    private fun canonicalHost(rawAuthority: String?, port: Int): String? {
        val authority = rawAuthority ?: return null
        if (authority.isBlank() || '@' in authority) return null
        val rawHost = if (port == 443) authority.substringBeforeLast(':') else authority
        if (rawHost.isBlank() || ':' in rawHost || rawHost.endsWith('.')) return null

        return try {
            val host = IDN.toASCII(rawHost, IDN.USE_STD3_ASCII_RULES).lowercase(Locale.ROOT)
            if (host.isEmpty() || host.length > 253 || hasNumericFinalLabel(host)) return null
            val labels = host.split('.')
            if (labels.any { label ->
                    label.isEmpty() || label.length > 63 ||
                        label.startsWith('-') || label.endsWith('-') ||
                        !label.all { it.isLetterOrDigit() || it == '-' }
                }) return null
            host
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    // WHATWG URL parsing treats a numeric final label as an IPv4 candidate.
    // Reject it here too so Kotlin fallback and Rust never disagree on IP hosts.
    private fun hasNumericFinalLabel(host: String): Boolean {
        val finalLabel = host.substringAfterLast('.')
        return finalLabel.matches(Regex("(?i)(0x[0-9a-f]*|[0-9]+)"))
    }
}
