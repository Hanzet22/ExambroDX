package org.exambrodx.security

import android.content.SharedPreferences

/**
 * Proctor-controlled host policy storage.
 *
 * The allowlist and blocklist are provisioned exclusively by the Proctor
 * Version of ExambroDX. The student examination UI offers no way to add,
 * edit or remove hosts; the only host a student session trusts beyond the
 * proctor provision is the exam origin opened from a proctor-provided link,
 * QR code or directory entry.
 */
internal object ProctorHostPolicy {
    const val ALLOWED_HOSTS_KEY = "proctor_allowed_exact_https_hosts"
    const val BLOCKED_HOSTS_KEY = "proctor_blocked_exact_https_hosts"

    fun allowedHosts(prefs: SharedPreferences): Set<String> =
        prefs.getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()

    fun blockedHosts(prefs: SharedPreferences): Set<String> =
        prefs.getStringSet(BLOCKED_HOSTS_KEY, emptySet()).orEmpty()
}
