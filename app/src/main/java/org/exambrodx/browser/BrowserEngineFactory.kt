package org.exambrodx.browser

import android.content.Context

/**
 * Central renderer selection point.
 *
 * Keep GeckoView opt-in until API 29/API 36 device smoke tests and BrowserEngine parity checks pass.
 * Shipping builds therefore continue to use Android System WebView by default.
 */
object BrowserEngineFactory {
    private const val ENABLE_GECKOVIEW_RENDERER = false

    fun createProduction(context: Context): BrowserEngine =
        if (ENABLE_GECKOVIEW_RENDERER) {
            GeckoViewBrowserEngine(context)
        } else {
            WebViewBrowserEngine(context)
        }
}
