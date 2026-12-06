package org.exambrodx

internal data class ExamBridgeState(
    val status: String,
    val currentUrl: String,
    val allowedHostCount: Int
)

internal object ExamBridgeSnapshot {
    @Volatile
    private var current = ExamBridgeState(
        status = "Ready. Enter an HTTPS examination URL.",
        currentUrl = "",
        allowedHostCount = 0
    )

    fun update(status: String, currentUrl: String?, allowedHostCount: Int) {
        current = ExamBridgeState(
            status = status,
            currentUrl = currentUrl.orEmpty(),
            allowedHostCount = allowedHostCount.coerceAtLeast(0)
        )
    }

    fun read(): ExamBridgeState = current
}
