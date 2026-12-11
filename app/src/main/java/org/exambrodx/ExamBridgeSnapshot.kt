package org.exambrodx

internal data class ExamBridgeState(
    val status: String,
    val currentUrl: String,
    val allowedHostCount: Int,
    val originHost: String,
    val policyEngine: String
)

internal object ExamBridgeSnapshot {
    const val ENGINE_NATIVE = "rust-native"
    const val ENGINE_KOTLIN_FALLBACK = "kotlin-fallback"

    @Volatile
    private var current = ExamBridgeState(
        status = "Ready. Enter an HTTPS examination URL.",
        currentUrl = "",
        allowedHostCount = 0,
        originHost = "",
        policyEngine = ENGINE_KOTLIN_FALLBACK
    )

    fun update(
        status: String,
        currentUrl: String?,
        allowedHostCount: Int,
        originHost: String?,
        nativePolicyEngine: Boolean
    ) {
        current = ExamBridgeState(
            status = status,
            currentUrl = currentUrl.orEmpty(),
            allowedHostCount = allowedHostCount.coerceAtLeast(0),
            originHost = originHost.orEmpty(),
            policyEngine = if (nativePolicyEngine) ENGINE_NATIVE else ENGINE_KOTLIN_FALLBACK
        )
    }

    fun read(): ExamBridgeState = current
}
