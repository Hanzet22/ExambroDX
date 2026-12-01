package org.exambrodx.security

/**
 * Thin JNI facade. If native loading fails, deterministic URL checks fall back
 * to the Kotlin implementation. DNS is never resolved by this class.
 */
object RustUrlPolicy {
    @Volatile
    private var nativeAvailable: Boolean = try {
        System.loadLibrary("exambrodx_policy")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    @JvmStatic
    private external fun nativeAllowsMainFrameNavigation(
        url: String,
        newlineDelimitedAllowedHosts: String
    ): Boolean

    fun allowsMainFrameNavigation(url: String, allowedHosts: Set<String>): Boolean {
        if (nativeAvailable) {
            try {
                return nativeAllowsMainFrameNavigation(
                    url,
                    allowedHosts.sorted().joinToString("\n")
                )
            } catch (_: LinkageError) {
                nativeAvailable = false
            }
        }
        return ExamUrlPolicy.allowsMainFrameNavigation(url, allowedHosts)
    }

    fun isNativeAvailable(): Boolean = nativeAvailable
}
