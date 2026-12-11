package org.exambrodx.browser

import android.content.Context
import android.util.Log

/**
 * Emulator-only renderer selection. Prefers GeckoView so CI exercises the
 * alternative engine; if GeckoView initialization fails, the build-included
 * system WebView engine takes over so emulator sessions still run.
 */
object BrowserEngineFactory {
    private const val TAG = "ExambroDX.BrowserEngineFactory"

    fun createProduction(context: Context): BrowserEngine {
        val gecko = runCatching { GeckoViewBrowserEngine(context) }
        gecko.onSuccess { Log.i(TAG, "GeckoView engine initialized") }
        gecko.onFailure { error ->
            Log.w(TAG, "GeckoView engine unavailable; falling back to the system WebView engine", error)
        }
        return gecko.getOrElse { WebViewBrowserEngine(context) }
    }
}
