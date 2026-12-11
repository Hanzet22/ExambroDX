package org.exambrodx.security

/**
 * Native fast path for exact-host navigation policy and session-origin
 * continuity, executed by the Rust core behind the C++ JNI bridge.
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

    val usesNativeEngine: Boolean get() = nativeAvailable

    private external fun nativeAllowsMainFrameNavigation(
        rawUrl: String,
        allowedHosts: Array<String>
    ): Boolean

    private external fun nativeBlocksMainFrameNavigation(
        rawUrl: String,
        blockedHosts: Array<String>
    ): Boolean

    private external fun nativeAllowsSessionOrigin(
        rawUrl: String,
        pinnedHost: String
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

    fun blocksMainFrameNavigation(rawUrl: String, blockedHosts: Set<String>): Boolean {
        if (!nativeAvailable) {
            return ExamUrlPolicy.blocksMainFrameNavigation(rawUrl, blockedHosts)
        }
        return runCatching {
            nativeBlocksMainFrameNavigation(rawUrl, blockedHosts.toTypedArray())
        }.getOrElse {
            ExamUrlPolicy.blocksMainFrameNavigation(rawUrl, blockedHosts)
        }
    }

    fun allowsSessionOrigin(rawUrl: String, pinnedHost: String): Boolean {
        if (!nativeAvailable) {
            return ExamUrlPolicy.allowsSessionOrigin(rawUrl, pinnedHost)
        }
        return runCatching {
            nativeAllowsSessionOrigin(rawUrl, pinnedHost)
        }.getOrElse {
            ExamUrlPolicy.allowsSessionOrigin(rawUrl, pinnedHost)
        }
    }
}
