package org.exambrodx.security

/**
 * Native fast path for exact-host navigation policy.
 *
 * Kotlin's implementation remains the fallback if either native library is
 * unavailable, so a packaging or device ABI problem never disables the
 * application's URL security checks.
 */
internal object NativeExamUrlPolicy {
    private val nativeAvailable: Boolean = runCatching {
        System.loadLibrary("exambrodx_policy_core")
        System.loadLibrary("exambrodx_policy_bridge")
    }.isSuccess

    private external fun nativeAllowsMainFrameNavigation(
        rawUrl: String,
        allowedHosts: Array<String>
    ): Boolean

    fun allowsMainFrameNavigation(rawUrl: String, allowedHosts: Set<String>): Boolean {
        if (!nativeAvailable) {
            return ExamUrlPolicy.allowsMainFrameNavigation(rawUrl, allowedHosts)
        }
        return runCatching {
            nativeAllowsMainFrameNavigation(rawUrl, allowedHosts.toTypedArray())
        }.getOrElse {
            ExamUrlPolicy.allowsMainFrameNavigation(rawUrl, allowedHosts)
        }
    }
}
