package org.exambrodx.browser

import android.content.Context

/** Emulator-only renderer selection; this flavor packages and exercises GeckoView. */
object BrowserEngineFactory {
    fun createProduction(context: Context): BrowserEngine = GeckoViewBrowserEngine(context)
}
