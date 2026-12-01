package org.exambrodx

internal object ExamBridgeSnapshot {
    @Volatile
    private var current: Map<String, Any> = mapOf(
        "status" to "Ready. Enter an HTTPS examination URL.",
        "currentUrl" to "",
        "allowedHostCount" to 0
    )

    fun update(status: String, currentUrl: String?, allowedHostCount: Int) {
        current = mapOf(
            "status" to status,
            "currentUrl" to (currentUrl ?: ""),
            "allowedHostCount" to allowedHostCount
        )
    }

    fun read(): Map<String, Any> = current
}
