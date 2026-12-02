package org.exambrodx.platform;

import android.webkit.WebSettings;
import android.webkit.WebView;

/**
 * Keeps security-sensitive Android WebView defaults in one Java framework adapter.
 * The external exam page still runs JavaScript, but receives no native JS bridge.
 */
public final class WebViewSettingsAdapter {
    private WebViewSettingsAdapter() {}

    @SuppressWarnings("deprecation")
    public static void configure(WebView webView) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setGeolocationEnabled(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setSafeBrowsingEnabled(true);
    }
}
