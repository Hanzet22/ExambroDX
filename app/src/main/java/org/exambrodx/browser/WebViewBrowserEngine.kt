package org.exambrodx.browser

import android.content.Context
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import org.exambrodx.platform.WebViewSettingsAdapter

/**
 * Android System WebView implementation of [BrowserEngine].
 *
 * All public operations are expected to be called on the main thread, matching WebView's
 * threading contract. Navigation is denied unless the host explicitly returns ALLOW.
 */
class WebViewBrowserEngine(context: Context) : BrowserEngine {
    private val webView = WebView(context).apply {
        WebViewSettingsAdapter.configure(this)
    }

    private val defaultUserAgentValue: String = webView.settings.userAgentString.orEmpty()
    private var client: BrowserEngine.Client? = null
    private var destroyed = false
    private var pendingFileResult: ((List<Uri>?) -> Unit)? = null

    override val view: View
        get() = webView

    override val canGoBack: Boolean
        get() = !destroyed && webView.canGoBack()

    override val canGoForward: Boolean
        get() = !destroyed && webView.canGoForward()

    override val currentUrl: String?
        get() = if (destroyed) null else webView.url?.takeUnless { it == "about:blank" }

    override val defaultUserAgent: String
        get() = defaultUserAgentValue

    override fun setUserAgentOverride(userAgent: String?) {
        checkAlive()
        webView.settings.userAgentString = userAgent?.takeIf { it.isNotBlank() } ?: defaultUserAgentValue
    }

    override fun onPause() {
        if (!destroyed) webView.onPause()
    }

    override fun onResume() {
        if (!destroyed) webView.onResume()
    }

    init {
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val target = request.url
                val decision = if (request.isForMainFrame) {
                    client?.onNavigationRequest(
                        NavigationRequest(
                            uri = target,
                            isMainFrame = true,
                            isRedirect = request.isRedirect,
                            hasUserGesture = request.hasGesture()
                        )
                    ) ?: NavigationDecision.BLOCK
                } else {
                    // Subframes are not silently granted the host's top-level navigation policy.
                    client?.onNavigationRequest(
                        NavigationRequest(
                            uri = target,
                            isMainFrame = false,
                            isRedirect = request.isRedirect,
                            hasUserGesture = request.hasGesture()
                        )
                    ) ?: NavigationDecision.BLOCK
                }

                return when (decision) {
                    NavigationDecision.ALLOW -> false
                    NavigationDecision.BLOCK -> true
                    NavigationDecision.EXTERNAL -> {
                        client?.onExternalNavigationRequest(target)
                        true
                    }
                }
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (url == "about:blank") return
                client?.onPageStarted(url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url == "about:blank") return
                client?.onPageFinished(url)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                if (request.isForMainFrame) {
                    client?.onLoadError(
                        request.url.toString(),
                        error.errorCode,
                        error.description?.toString().orEmpty()
                    )
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                if (request.isForMainFrame) {
                    client?.onHttpError(request.url.toString(), errorResponse.statusCode)
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: android.net.http.SslError
            ) {
                handler.cancel()
                client?.onTlsError(error.url.orEmpty())
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
                client?.onUnsafeResource(request.url.toString())
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                client?.onProgressChanged(newProgress.coerceIn(0, 100))
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: android.webkit.ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                pendingFileResult?.invoke(null)
                val deliverResult: (List<Uri>?) -> Unit = { selected ->
                    filePathCallback.onReceiveValue(selected?.toTypedArray())
                }
                pendingFileResult = deliverResult

                val acceptedTypes = fileChooserParams.acceptTypes
                    .flatMap { it.split(",") }
                    .map { it.trim() }
                    .filter { it.contains('/') && !it.contains(' ') && !it.contains(';') }
                    .distinct()
                    .ifEmpty { listOf("*/*") }

                client?.onFileChooser(
                    FileChooserRequest(
                        acceptedMimeTypes = acceptedTypes,
                        allowMultiple = fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                    )
                ) { selected ->
                    if (pendingFileResult === deliverResult) {
                        pendingFileResult = null
                    }
                    deliverResult(selected?.filter { it.scheme == "content" }?.distinct())
                } ?: run {
                    pendingFileResult?.invoke(null)
                    pendingFileResult = null
                }
                return true
            }
        }
    }

    override fun setClient(client: BrowserEngine.Client) {
        checkAlive()
        this.client = client
    }

    override fun loadUrl(url: String) {
        checkAlive()
        webView.loadUrl(url)
    }

    override fun goBack() {
        if (canGoBack) webView.goBack()
    }

    override fun goForward() {
        if (canGoForward) webView.goForward()
    }

    override fun reload() {
        checkAlive()
        webView.reload()
    }

    override fun stopLoading() {
        if (!destroyed) webView.stopLoading()
    }

    override fun clearWebsiteData(onComplete: (Result<Unit>) -> Unit) {
        checkAlive()
        pendingFileResult?.invoke(null)
        pendingFileResult = null
        try {
            webView.stopLoading()
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
            webView.clearSslPreferences()
            android.webkit.WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies {
                CookieManager.getInstance().flush()
                // Clear the visible document too; the Activity resets its current-URL state.
                webView.loadDataWithBaseURL("about:blank", "", "text/html", "UTF-8", null)
                onComplete(Result.success(Unit))
            }
        } catch (error: Exception) {
            onComplete(Result.failure(error))
        }
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        pendingFileResult?.invoke(null)
        pendingFileResult = null
        client = null
        webView.stopLoading()
        webView.webChromeClient = null
        webView.webViewClient = WebViewClient()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    private fun checkAlive() {
        check(!destroyed) { "Browser engine has already been destroyed." }
    }
}
