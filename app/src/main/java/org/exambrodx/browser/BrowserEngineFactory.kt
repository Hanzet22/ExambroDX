package org.exambrodx.browser

import android.content.Context
import org.exambrodx.BuildConfig

/**
 * Central renderer selection point.
 *
 * The emulator-only CI flavor exercises GeckoView while shipping ARM64 builds keep
 * Android System WebView selected until physical-device parity checks are complete.
 */
object BrowserEngineFactory {
    fun createProduction(context: Context): BrowserEngine =
        if (BuildConfig.ENABLE_GECKOVIEW_RENDERER) {
            GeckoViewBrowserEngine(context)
        } else {
            WebViewBrowserEngine(context)
        }
}
