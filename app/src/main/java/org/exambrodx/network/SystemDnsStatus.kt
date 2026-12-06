package org.exambrodx.network

import android.net.LinkProperties

/**
 * Read-only view of Android's active system DNS configuration.
 *
 * This class deliberately does not resolve hostnames or create DNS sockets.
 * Actual resolution remains owned by Android's system resolver and WebView.
 */
data class SystemDnsStatus(
    val description: String,
    val privateDnsActive: Boolean,
    val privateDnsServerName: String?
) {
    companion object {
        fun from(properties: LinkProperties?): SystemDnsStatus {
            if (properties == null) {
                return SystemDnsStatus(
                    description = "DNS: no active network; waiting for Android connectivity.",
                    privateDnsActive = false,
                    privateDnsServerName = null
                )
            }

            val active = properties.isPrivateDnsActive()
            val strictHost = properties.getPrivateDnsServerName()
            val description = when {
                active && !strictHost.isNullOrBlank() ->
                    "DNS: Private DNS strict mode active ($strictHost). Using Android resolver."
                active ->
                    "DNS: Private DNS active (opportunistic mode). Using Android resolver."
                else ->
                    "DNS: Private DNS inactive. Using Android system DNS."
            }
            return SystemDnsStatus(description, active, strictHost)
        }
    }
}
