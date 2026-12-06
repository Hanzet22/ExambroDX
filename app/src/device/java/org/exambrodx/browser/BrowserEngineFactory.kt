package org.exambrodx.browser

import android.content.Context

/** Production ARM64 renderer selection. GeckoView is not packaged in this flavor. */
object BrowserEngineFactory {
    fun createProduction(context: Context): BrowserEngine = WebViewBrowserEngine(context)
}
