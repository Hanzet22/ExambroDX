package org.exambrodx

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.exambrodx.security.ExamUrlPolicy
import org.exambrodx.security.RustUrlPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceValidationTest {
    @Test
    fun activityLaunchesAndExposesAccessibleStatusControls() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                assertNotNull(root)
                assertNotNull(findByDescription(root, "Browser status"))
                assertNotNull(findByDescription(root, "Android system DNS and Private DNS status"))
                assertNotNull(findByDescription(root, "Exam session state"))
            }
        }
    }

    @Test
    fun webViewKeepsLocalFileAccessAndMixedContentDisabled() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val webView = findWebView(root)
                assertNotNull(webView)
                val settings = requireNotNull(webView).settings
                assertFalse(settings.allowFileAccess)
                assertFalse(settings.allowContentAccess)
                assertFalse(settings.allowFileAccessFromFileURLs)
                assertFalse(settings.allowUniversalAccessFromFileURLs)
                assertTrue(settings.mixedContentMode == android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW)
                assertFalse(settings.javaScriptCanOpenWindowsAutomatically)
                assertFalse(settings.supportMultipleWindows)
                assertTrue(settings.javaScriptEnabled)
                assertTrue(settings.domStorageEnabled)
            }
        }
    }

    @Test
    fun nativePolicyOrKotlinFallbackEnforcesExactHostRules() {
        // On an ARM64 device the JNI library should load. Other emulator ABIs
        // may exercise the documented Kotlin fallback instead.
        val allowed = setOf("exam.example")
        assertTrue(RustUrlPolicy.allowsMainFrameNavigation("https://exam.example/start", allowed))
        assertFalse(RustUrlPolicy.allowsMainFrameNavigation("https://exam.example.attacker.test/", allowed))
        assertFalse(ExamUrlPolicy.allowsMainFrameNavigation("http://exam.example/", allowed))
    }

    private fun findByDescription(view: View, description: String): View? {
        if (view.contentDescription == description) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findByDescription(view.getChildAt(index), description)?.let { return it }
            }
        }
        return null
    }

    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findWebView(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }
}
