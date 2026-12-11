package org.exambrodx.browser

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebRequestError

/**
 * GeckoView implementation of BrowserEngine.
 *
 * This adapter is compiled only in the x86_64 CI source set. The shipping ARM64
 * device source set contains only the WebView factory and does not package GeckoView.
 */
class GeckoViewBrowserEngine(context: Context) : BrowserEngine {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val geckoView = GeckoView(context)
    private val runtime = GeckoRuntimeProvider.get(appContext)

    private var client: BrowserEngine.Client? = null
    private var currentUrlValue: String? = null
    private var session: GeckoSession? = null
    private var sessionActive = true
    private var destroyed = false
    private var canBack = false
    private var canForward = false
    private var pendingFilePrompt: GeckoSession.PromptDelegate.FilePrompt? = null
    private var pendingFileResult: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? = null

    override val view: View
        get() = geckoView

    override val canGoBack: Boolean
        get() = !destroyed && canBack

    override val canGoForward: Boolean
        get() = !destroyed && canForward

    override val currentUrl: String?
        get() = currentUrlValue

    override val defaultUserAgent: String
        get() = GeckoSession.getDefaultUserAgent()

    override fun setUserAgentOverride(userAgent: String?) {
        checkAlive()
        session?.settings?.setUserAgentOverride(userAgent?.takeIf { it.isNotBlank() })
    }

    override fun onPause() {
        sessionActive = false
        session?.setActive(false)
    }

    override fun onResume() {
        sessionActive = true
        session?.setActive(true)
    }

    init {
        openSession()
    }

    private fun openSession() {
        check(!destroyed)
        val next = GeckoSession()
        next.setContentDelegate(object : GeckoSession.ContentDelegate {})
        next.setNavigationDelegate(object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, value: Boolean) {
                canBack = value
            }

            override fun onCanGoForward(session: GeckoSession, value: Boolean) {
                canForward = value
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val uri = Uri.parse(request.uri)
                val mainFrame = true
                val decision = client?.onNavigationRequest(
                    NavigationRequest(
                        uri = uri,
                        isMainFrame = mainFrame,
                        isRedirect = request.isRedirect,
                        hasUserGesture = request.hasUserGesture
                    )
                ) ?: NavigationDecision.BLOCK

                return when (decision) {
                    NavigationDecision.ALLOW -> GeckoResult.fromValue(AllowOrDeny.ALLOW)
                    NavigationDecision.BLOCK -> GeckoResult.fromValue(AllowOrDeny.DENY)
                    NavigationDecision.EXTERNAL -> {
                        client?.onExternalNavigationRequest(uri)
                        GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                }
            }

            override fun onSubframeLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val uri = Uri.parse(request.uri)
                val decision = client?.onNavigationRequest(
                    NavigationRequest(
                        uri = uri,
                        isMainFrame = false,
                        isRedirect = request.isRedirect,
                        hasUserGesture = request.hasUserGesture
                    )
                ) ?: NavigationDecision.BLOCK

                return when (decision) {
                    NavigationDecision.ALLOW -> GeckoResult.fromValue(AllowOrDeny.ALLOW)
                    NavigationDecision.BLOCK -> GeckoResult.fromValue(AllowOrDeny.DENY)
                    NavigationDecision.EXTERNAL -> {
                        client?.onExternalNavigationRequest(uri)
                        GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                }
            }

            override fun onNewSession(
                session: GeckoSession,
                uri: String
            ): GeckoResult<GeckoSession>? {
                // ExambroDX is a single-session exam browser; popups/new windows are denied.
                return null
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                val failedUrl = uri.orEmpty()
                if (error.category == WebRequestError.ERROR_CATEGORY_SECURITY) {
                    client?.onTlsError(failedUrl)
                } else {
                    client?.onLoadError(failedUrl, error.code, error.toString())
                }
                // Returning null keeps GeckoView's built-in network error handling.
                return null
            }
        })

        // Exam sessions do not grant camera, microphone, location, notifications,
        // persistent storage, autoplay, or other site permissions implicitly.
        next.setPermissionDelegate(object : GeckoSession.PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                callback.reject()
            }

            override fun onContentPermissionRequest(
                session: GeckoSession,
                permission: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> = GeckoResult.fromValue(
                GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
            )

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                callback.reject()
            }
        })

        next.setProgressDelegate(object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                currentUrlValue = url
                client?.onPageStarted(url)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                client?.onProgressChanged(progress.coerceIn(0, 100))
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (success) {
                    client?.onPageFinished(currentUrlValue.orEmpty())
                }
            }
        })

        next.setContentBlockingDelegate(object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent
            ) {
                if (event.getSafeBrowsingCategory() != ContentBlocking.SafeBrowsing.NONE) {
                    client?.onUnsafeResource(event.uri)
                }
            }
        })

        next.setPromptDelegate(object : GeckoSession.PromptDelegate {
            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                dismissPendingFilePrompt()
                pendingFilePrompt = prompt

                val mimeTypes = prompt.mimeTypes
                    ?.flatMap { it.split(",") }
                    ?.map { it.trim() }
                    ?.filter { it.contains('/') && !it.contains(' ') && !it.contains(';') }
                    ?.distinct()
                    .orEmpty()
                    .ifEmpty { listOf("*/*") }

                val request = FileChooserRequest(
                    acceptedMimeTypes = mimeTypes,
                    allowMultiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
                )

                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingFileResult = result
                val deliver: (List<Uri>?) -> Unit = deliver@{ selected ->
                    // The picker may return after the prompt was dismissed or the engine
                    // was destroyed. Never complete a stale Gecko prompt or clear a newer one.
                    if (pendingFilePrompt !== prompt) return@deliver
                    pendingFilePrompt = null
                    pendingFileResult = null
                    val safeUris = selected
                        ?.filter { it.scheme == "content" }
                        ?.distinct()
                        .orEmpty()
                    val response = if (safeUris.isEmpty()) {
                        prompt.dismiss()
                    } else {
                        prompt.confirm(appContext, safeUris.toTypedArray())
                    }
                    result.complete(response)
                }

                client?.onFileChooser(request, deliver) ?: deliver(null)
                return result
            }
        })

        next.open(runtime)
        geckoView.setSession(next)
        session = next
        next.setActive(sessionActive)
        canBack = false
        canForward = false
    }

    override fun setClient(client: BrowserEngine.Client) {
        checkAlive()
        this.client = client
    }

    override fun loadUrl(url: String) {
        checkAlive()
        currentUrlValue = url
        session?.loadUri(url)
    }

    override fun goBack() {
        if (canGoBack) session?.goBack()
    }

    override fun goForward() {
        if (canGoForward) session?.goForward()
    }

    override fun reload() {
        checkAlive()
        session?.reload()
    }

    override fun stopLoading() {
        if (!destroyed) session?.stop()
    }

    override fun clearWebsiteData(onComplete: (Result<Unit>) -> Unit) {
        checkAlive()
        dismissPendingFilePrompt()
        val oldSession = session
        try {
            oldSession?.stop()
            geckoView.releaseSession()
            oldSession?.close()
            session = null
            currentUrlValue = null
            canBack = false
            canForward = false

            runtime.storageController.clearData(StorageController.ClearFlags.ALL)
                .then<Void> { _: Void? ->
                    mainHandler.post {
                        if (destroyed) {
                            onComplete(Result.failure(IllegalStateException("Browser engine was destroyed.")))
                        } else {
                            runCatching { openSession() }
                                .onSuccess { onComplete(Result.success(Unit)) }
                                .onFailure { onComplete(Result.failure(it)) }
                        }
                    }
                    GeckoResult.fromValue<Void>(null)
                }
                .exceptionally<Void> { error: Throwable ->
                    mainHandler.post {
                        if (!destroyed && session == null) runCatching { openSession() }
                        onComplete(Result.failure(error))
                    }
                    GeckoResult.fromValue<Void>(null)
                }
        } catch (error: Exception) {
            if (!destroyed && session == null) runCatching { openSession() }
            onComplete(Result.failure(error))
        }
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        dismissPendingFilePrompt()
        client = null
        runCatching { session?.stop() }
        runCatching { geckoView.releaseSession() }
        runCatching { session?.close() }
        session = null
        currentUrlValue = null
        (geckoView.parent as? ViewGroup)?.removeView(geckoView)
    }

    private fun dismissPendingFilePrompt() {
        val prompt = pendingFilePrompt ?: return
        val result = pendingFileResult
        pendingFilePrompt = null
        pendingFileResult = null
        runCatching { prompt.dismiss() }
            .onSuccess { response -> result?.complete(response) }
            .onFailure { error -> result?.completeExceptionally(error) }
    }

    private fun checkAlive() {
        check(!destroyed) { "Browser engine has already been destroyed." }
    }
}

private object GeckoRuntimeProvider {
    @Volatile
    private var instance: GeckoRuntime? = null

    fun get(context: Context): GeckoRuntime = instance ?: synchronized(this) {
        instance ?: createRuntime(context).also { instance = it }
    }

    private fun createRuntime(context: Context): GeckoRuntime {
        // GeckoRuntime is process-scoped; never let its singleton retain an Activity.
        val appContext = context.applicationContext
        val contentBlocking = ContentBlocking.Settings.Builder()
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .safeBrowsingProviders(ContentBlocking.GOOGLE_SAFE_BROWSING_PROVIDER)
            .build()
        val settings = GeckoRuntimeSettings.Builder()
            .contentBlocking(contentBlocking)
            .build()
        return GeckoRuntime.create(appContext, settings)
    }
}
