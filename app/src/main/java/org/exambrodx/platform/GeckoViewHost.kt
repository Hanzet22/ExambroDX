package org.exambrodx.platform

import android.content.Context
import android.widget.FrameLayout
import org.exambrodx.security.ExamUrlPolicy
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

/**
 * Process-scoped GeckoRuntime owner.
 *
 * Mozilla documents that GeckoRuntime can only be created once per process.
 * Keep it independent of Activity instances; sessions remain Activity-owned.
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
 * A thin GeckoView host with the same top-level HTTPS/host policy used by the
 * current System WebView implementation.
 *
 * This host is the Gecko engine foundation. MainActivity remains on System
 * WebView until file chooser, permission, download, data-clearing, and session
 * lifecycle parity have been implemented and tested.
 */
internal class GeckoViewHost(
    context: Context,
    private val allowedHosts: () -> Set<String>,
    private val listener: Listener
) : FrameLayout(context) {

    interface Listener {
        fun onLocationChanged(uri: String?)
        fun onProgressChanged(progress: Int)
        fun onPageStopped(success: Boolean)
        fun onNavigationCapabilities(canGoBack: Boolean, canGoForward: Boolean)
        fun onNavigationBlocked(uri: String)
    }

    private val geckoView = GeckoView(context)
    private val session = GeckoSession()
    private var canGoBack = false
    private var canGoForward = false

    init {
        addView(
            geckoView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        // Required by Mozilla's consumer quick-start workaround for Bug 1758212.
        session.contentDelegate = object : GeckoSession.ContentDelegate {}

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val allowed = ExamUrlPolicy.allowsMainFrameNavigation(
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
        }

        session.open(GeckoRuntimeOwner.get(context))
        geckoView.setSession(session)
    }

    fun load(url: String): Boolean {
        if (!ExamUrlPolicy.allowsMainFrameNavigation(url, allowedHosts())) {
            listener.onNavigationBlocked(url)
            return false
        }
        session.loadUri(url)
        return true
    }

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

    fun close() {
        session.close()
    }
}
