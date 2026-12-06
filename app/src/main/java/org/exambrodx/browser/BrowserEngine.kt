package org.exambrodx.browser

import android.net.Uri
import android.view.View

/**
 * Renderer-independent contract for the browser surface hosted by ExambroDX.
 *
 * Implementations own their engine-specific lifecycle and callbacks. The Activity owns
 * this interface and must not depend on WebView or GeckoSession APIs directly.
 */
interface BrowserEngine {
    /** Android view that the native Activity places in its browser layout. */
    val view: View

    val canGoBack: Boolean
    val canGoForward: Boolean
    val currentUrl: String?
    val defaultUserAgent: String

    fun setUserAgentOverride(userAgent: String?)
    fun onPause() {}
    fun onResume() {}

    fun setClient(client: Client)
    fun loadUrl(url: String)
    fun goBack()
    fun goForward()
    fun reload()
    fun stopLoading()

    /** Clears renderer-owned cookies, cache, storage, and history. */
    fun clearWebsiteData(onComplete: (Result<Unit>) -> Unit)

    /** Releases sessions, views, and engine-owned callbacks. Safe to call once. */
    fun destroy()

    interface Client {
        /** Return ALLOW to continue, BLOCK to cancel, or EXTERNAL to hand off explicitly. */
        fun onNavigationRequest(request: NavigationRequest): NavigationDecision =
            NavigationDecision.BLOCK

        fun onPageStarted(url: String) {}
        fun onProgressChanged(progress: Int) {}
        fun onPageFinished(url: String) {}
        fun onLoadError(url: String, code: Int, description: String) {}
        fun onHttpError(url: String, statusCode: Int) {}
        fun onTlsError(url: String) {}
        fun onUnsafeResource(url: String) {}
        /** External-scheme or explicitly external navigation; the renderer must cancel it. */
        fun onExternalNavigationRequest(uri: Uri) {}

        /** The host must complete the callback with selected content URIs or null. */
        fun onFileChooser(
            request: FileChooserRequest,
            callback: (List<Uri>?) -> Unit
        ) {
            callback(null)
        }
    }
}

enum class NavigationDecision {
    ALLOW,
    BLOCK,
    EXTERNAL
}

data class NavigationRequest(
    val uri: Uri,
    val isMainFrame: Boolean,
    val isRedirect: Boolean,
    val hasUserGesture: Boolean
)

data class FileChooserRequest(
    val acceptedMimeTypes: List<String>,
    val allowMultiple: Boolean
)
