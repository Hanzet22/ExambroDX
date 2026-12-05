package org.exambrodx.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.FrameLayout
import org.exambrodx.DiagnosticLogStore
import org.exambrodx.security.ExamUrlPolicy
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.StorageController

/**
 * Process-scoped GeckoRuntime owner.
 *
 * Mozilla documents that GeckoRuntime can only be created once per process.
 * Keep it independent of Activity instances; sessions remain browser-host-owned.
 */
internal object GeckoRuntimeOwner {
    @Volatile
    private var instance: GeckoRuntime? = null

    fun get(context: Context): GeckoRuntime {
        return instance ?: synchronized(this) {
            instance ?: GeckoRuntime.create(context.applicationContext).also {
                instance = it
            }
        }
    }
}

/**
 * GeckoView host with explicit navigation, file-selection, permission and download policy.
 *
 * MainActivity owns this host for the lifetime of its browser surface.
 * It never grants camera, microphone, geolocation, persistent storage or other site permissions
 * implicitly. Downloads are surfaced to the host as blocked events until a reviewed save flow
 * exists.
 */
internal class GeckoViewHost(
    context: Context,
    private val allowedHosts: () -> Set<String>,
    private val listener: Listener,
    restoredState: GeckoSession.SessionState? = null
) : FrameLayout(context) {

    interface Listener {
        fun onLocationChanged(uri: String?)
        fun onProgressChanged(progress: Int)
        fun onPageStopped(success: Boolean)
        fun onLoadError(uri: String?, category: Int, code: Int)
        fun onNavigationCapabilities(canGoBack: Boolean, canGoForward: Boolean)
        fun onNavigationBlocked(uri: String)
        fun onExternalResponseBlocked()
    }

    // Capture the application context while constructing the host on the UI thread.
    // GeckoResult failure callbacks may run off the UI thread and must not call View.getContext().
    private val appContext = context.applicationContext
    private val activity = context as? Activity
    private val runtime = GeckoRuntimeOwner.get(context)
    private val geckoView = GeckoView(context)
    private val session = GeckoSession()
    private var canGoBack = false
    private var canGoForward = false
    private var pendingFileResult: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? = null
    private var pendingFilePrompt: GeckoSession.PromptDelegate.FilePrompt? = null
    private var isClosed = false
    private var isClearingData = false
    private var latestSessionState: GeckoSession.SessionState? =
        restoredState?.let { GeckoSession.SessionState(it) }

    init {
        addView(
            geckoView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        // Required by Mozilla's consumer quick-start workaround for Bug 1758212.
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onExternalResponse(
                session: GeckoSession,
                response: org.mozilla.geckoview.WebResponse
            ) {
                DiagnosticLogStore.warn(
                    context,
                    "GeckoView",
                    "External response/download blocked; no download handler is enabled."
                )
                listener.onExternalResponseBlocked()
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                callback.reject()
            }

            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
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
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                return launchFilePicker(prompt)
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val allowed = ExamUrlPolicy.allowsNavigation(
                    request.uri,
                    allowedHosts()
                )
                if (!allowed) {
                    listener.onNavigationBlocked(request.uri)
                    return GeckoResult.deny()
                }
                return GeckoResult.allow()
            }

            override fun onSubframeLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val allowed = ExamUrlPolicy.allowsNavigation(
                    request.uri,
                    allowedHosts()
                )
                if (!allowed) {
                    listener.onNavigationBlocked(request.uri)
                    return GeckoResult.deny()
                }
                return GeckoResult.allow()
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                listener.onLocationChanged(url)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                listener.onLoadError(uri, error.category, error.code)
                // Returning null prevents loading a network-provided error page.
                return null
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                this@GeckoViewHost.canGoBack = canGoBack
                listener.onNavigationCapabilities(canGoBack, canGoForward)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                this@GeckoViewHost.canGoForward = canGoForward
                listener.onNavigationCapabilities(canGoBack, canGoForward)
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(session: GeckoSession, progress: Int) {
                listener.onProgressChanged(progress)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                listener.onPageStopped(success)
            }

            override fun onSessionStateChange(
                session: GeckoSession,
                sessionState: GeckoSession.SessionState
            ) {
                // Keep this only in memory. SessionState may contain form data.
                latestSessionState = GeckoSession.SessionState(sessionState)
            }
        }

        session.open(runtime)
        geckoView.setSession(session)
        restoredState?.let(session::restoreState)
    }

    private fun launchFilePicker(
        prompt: GeckoSession.PromptDelegate.FilePrompt
    ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
        val owner = activity
        if (owner == null || pendingFileResult != null ||
            (prompt.type != GeckoSession.PromptDelegate.FilePrompt.Type.SINGLE &&
                prompt.type != GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE)
        ) {
            return GeckoResult.fromValue(prompt.dismiss())
        }

        val mimeTypes = prompt.mimeTypes.orEmpty()
            .map { it.trim() }
            .filter { it.matches(Regex("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+*-]+")) }
            .distinct()
            .toTypedArray()

        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = if (mimeTypes.size == 1) mimeTypes[0] else "*/*"
            if (mimeTypes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes)
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            putExtra(
                Intent.EXTRA_ALLOW_MULTIPLE,
                prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
        pendingFilePrompt = prompt
        pendingFileResult = result
        return try {
            owner.startActivityForResult(
                Intent.createChooser(picker, "Choose exam attachment"),
                FILE_PICKER_REQUEST
            )
            result
        } catch (error: ActivityNotFoundException) {
            pendingFilePrompt = null
            pendingFileResult = null
            DiagnosticLogStore.warn(context, "GeckoView", "No compatible document picker is available.")
            GeckoResult.fromValue(prompt.dismiss())
        }
    }

    /** Forward the Activity result for FILE_PICKER_REQUEST from the owning Activity. */
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != FILE_PICKER_REQUEST) return false
        val prompt = pendingFilePrompt
        val result = pendingFileResult
        pendingFilePrompt = null
        pendingFileResult = null
        if (prompt == null || result == null) return true

        if (resultCode != Activity.RESULT_OK || data == null) {
            result.complete(prompt.dismiss())
            return true
        }

        val selected = buildList {
            val clip: ClipData? = data.clipData
            if (clip != null) {
                for (index in 0 until clip.itemCount) add(clip.getItemAt(index).uri)
            } else {
                data.data?.let(::add)
            }
        }.filter { it.scheme == ContentResolverScheme }
            .distinct()

        if (selected.isEmpty()) {
            result.complete(prompt.dismiss())
        } else if (prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE) {
            result.complete(prompt.confirm(context, selected.toTypedArray()))
        } else {
            result.complete(prompt.confirm(context, selected.first()))
        }
        return true
    }

    fun load(url: String): Boolean {
        if (isClosed || !ExamUrlPolicy.allowsNavigation(url, allowedHosts())) {
            listener.onNavigationBlocked(url)
            return false
        }
        session.loadUri(url)
        return true
    }

    fun canGoBack(): Boolean = canGoBack

    fun canGoForward(): Boolean = canGoForward

    /** Returns an in-memory copy for configuration-change retention only. */
    fun retainedSessionState(): GeckoSession.SessionState? =
        latestSessionState?.let { GeckoSession.SessionState(it) }

    fun goBack() {
        if (canGoBack) session.goBack()
    }

    fun goForward() {
        if (canGoForward) session.goForward()
    }

    fun reload() {
        session.reload()
    }

    fun stop() {
        session.stop()
    }

    fun setHostActive(active: Boolean) {
        if (!isClosed && session.isOpen) session.setActive(active)
    }

    /**
     * Close all sessions before clearing profile data, as required by Mozilla.
     * The same session is reopened after the asynchronous clear completes.
     */
    fun clearWebsiteData(onComplete: (Boolean) -> Unit) {
        if (isClosed || isClearingData) {
            onComplete(false)
            return
        }
        isClearingData = true
        latestSessionState = null
        val flags = StorageController.ClearFlags.SITE_DATA or
            StorageController.ClearFlags.SITE_SETTINGS
        geckoView.releaseSession()
        session.close()
        runtime.storageController.clearData(flags).accept(
            { _ ->
                post {
                    if (isClosed) {
                        isClearingData = false
                        return@post
                    }
                    session.open(runtime)
                    geckoView.setSession(session)
                    isClearingData = false
                    onComplete(true)
                }
            },
            { error ->
                DiagnosticLogStore.error(appContext, "GeckoView", "Unable to clear Gecko profile data.", error)
                post {
                    if (isClosed) {
                        isClearingData = false
                        return@post
                    }
                    session.open(runtime)
                    geckoView.setSession(session)
                    isClearingData = false
                    onComplete(false)
                }
            }
        )
    }

    fun close() {
        if (isClosed) return
        isClosed = true
        pendingFileResult?.let { result ->
            pendingFilePrompt?.let { prompt ->
                runCatching { result.complete(prompt.dismiss()) }
            }
        }
        pendingFileResult = null
        pendingFilePrompt = null
        if (!isClearingData && session.isOpen) {
            session.setActive(false)
            geckoView.releaseSession()
            session.close()
        }
    }

    private companion object {
        const val FILE_PICKER_REQUEST = 4202
        const val ContentResolverScheme = "content"
    }
}
