package org.exambrodx.security;

/**
 * Optional JNI adapter for the platform-independent Rust URL policy.
 *
 * The app remains usable with its Kotlin policy when the native library is
 * unavailable. No page content, credentials, cookies, or exam answers cross
 * this interface.
 */
public final class NativeExamUrlPolicy {
    private static final boolean AVAILABLE;

    static {
        boolean loaded = false;
        try {
            System.loadLibrary("exambrodx_core");
            loaded = true;
        } catch (UnsatisfiedLinkError ignored) {
            // Kotlin remains the fail-closed fallback when the native library
            // is not packaged for the current build or ABI.
        }
        AVAILABLE = loaded;
    }

    private NativeExamUrlPolicy() {}

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    public static native boolean allowsMainFrameNavigation(
        String rawUrl,
        String[] allowedHosts
    );
}
