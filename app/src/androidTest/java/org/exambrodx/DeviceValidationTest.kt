package org.exambrodx

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.exambrodx.security.ExamUrlPolicy
import org.exambrodx.security.RustUrlPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceValidationTest {
    @Before
    fun clearSessionRecoveryMarker() {
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("exambrodx_local_preferences", 0)
            .edit()
            .remove("session_recovery_required")
            .commit()
    }

    @Test
    fun interruptedSessionRecoveryKeepsBrowserLockedUntilCleanup() {
        val preferences = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("exambrodx_local_preferences", 0)
        assertTrue(preferences.edit().putBoolean("session_recovery_required", true).commit())

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val address = requireNotNull(findEditText(root))
                val state = requireNotNull(
                    findByDescription(root, "Exam session state")
                ) as TextView
                val secure = (activity.window.attributes.flags and
                    WindowManager.LayoutParams.FLAG_SECURE) != 0

                assertTrue(
                    "Recovery must be visible while cleanup is pending or after it completes",
                    state.text.toString().contains("recovery", ignoreCase = true)
                )
                if (preferences.getBoolean("session_recovery_required", false)) {
                    assertFalse("Address entry must stay locked during recovery", address.isEnabled)
                    assertTrue("FLAG_SECURE must stay enabled during recovery", secure)
                } else {
                    assertTrue("Address entry unlocks only after recovery cleanup", address.isEnabled)
                    assertFalse("FLAG_SECURE clears after recovery cleanup", secure)
                }
            }
        }
    }

    @Test
    fun activityLaunchesAndExposesAccessibleStatusControls() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                assertNotNull(root)
                assertNotNull(findByDescription(root, "Browser status"))
                assertNotNull(findByDescription(root, "Android system DNS and Private DNS status"))
                assertNotNull(findByDescription(root, "Exam session state"))
                requireButton(root, "Stop")
                requireButton(root, "Enter focus mode")
            }
        }
    }

    @Test
    fun stopControlStopsLoadingWithoutChangingSessionState() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                requireButton(root, "Stop").performClick()

                val browserStatus = requireNotNull(
                    findByDescription(root, "Browser status")
                ) as TextView
                val sessionState = requireNotNull(
                    findByDescription(root, "Exam session state")
                ) as TextView

                assertTrue(browserStatus.text.toString().contains("loading stopped"))
                assertTrue(sessionState.text.toString().contains("idle"))
            }
        }
    }

    @Test
    fun focusedFullscreenModeCanBeEnteredAndExited() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                requireButton(root, "Enter focus mode").performClick()

                val exitButton = requireButton(root, "Exit focus mode")
                val browserStatus = requireNotNull(
                    findByDescription(root, "Browser status")
                ) as TextView
                assertTrue(browserStatus.text.toString().contains("Focus mode enabled"))

                exitButton.performClick()
                requireButton(root, "Enter focus mode")
                assertTrue(browserStatus.text.toString().contains("Focus mode disabled"))
            }
        }
    }

    @Test
    fun focusedFullscreenModeRestoresAfterActivityRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                requireButton(root, "Enter focus mode").performClick()
                requireButton(root, "Exit focus mode")
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                requireButton(root, "Exit focus mode")
                val environment = requireNotNull(
                    findByDescription(root, "Exam environment status")
                ) as TextView
                assertTrue(environment.text.toString().contains("focus mode on"))
            }
        }
    }

    @Test
    fun nativeControlsAreScrollableAndWebViewHasItsOwnContentRegion() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val scrollView = findScrollView(root)
                val webView = findWebView(root)

                assertNotNull("Native controls should be inside a scroll container", scrollView)
                assertNotNull("Browser content region should exist", webView)
                assertFalse(
                    "WebView content must not be nested inside the controls scroll container",
                    isDescendant(scrollView, webView)
                )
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
                assertFalse(settings.supportMultipleWindows())
                assertTrue(settings.javaScriptEnabled)
                assertTrue(settings.domStorageEnabled)
            }
        }
    }

    @Test
    fun editedAddressCannotStartSessionForPreviouslyOpenedHost() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val address = requireNotNull(findEditText(root))
                address.setText("https://exam.example")
                requireButton(root, "Open").performClick()
                address.setText("https://different.example")
                requireButton(root, "Start exam session").performClick()

                val sessionState = requireNotNull(findByDescription(root, "Exam session state")) as TextView
                assertTrue(sessionState.text.toString().contains("idle"))
                assertTrue(address.isEnabled)
            }
        }
    }

    @Test
    fun activeSessionCannotManuallyClearWebsiteData() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val address = requireNotNull(findEditText(root))
                address.setText("https://exam.example")
                requireButton(root, "Open").performClick()
                requireButton(root, "Start exam session").performClick()
                requireButton(root, "Clear website data").performClick()

                val sessionState = requireNotNull(findByDescription(root, "Exam session state")) as TextView
                assertTrue(sessionState.text.toString().contains("active"))
                assertFalse(address.isEnabled)
            }
        }
    }

    @Test
    fun activeExamSessionEnablesSecureWindowAndExposesEnvironmentStatus() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val address = requireNotNull(findEditText(root))
                address.setText("https://exam.example")
                requireButton(root, "Open").performClick()
                requireButton(root, "Start exam session").performClick()
                val secureFlags = activity.window.attributes.flags
                assertTrue((secureFlags and WindowManager.LayoutParams.FLAG_SECURE) != 0)
                val status = requireNotNull(findByDescription(root, "Exam environment status")) as TextView
                assertTrue(status.text.toString().contains("secure-window flag enabled"))
                assertTrue(status.text.toString().contains("device mode"))
            }
        }
    }

    @Test
    fun activeExamSessionRestoresAfterActivityRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val address = requireNotNull(findEditText(root))
                address.setText("https://exam.example")
                requireButton(root, "Open").performClick()
                requireButton(root, "Start exam session").performClick()
                assertFalse(address.isEnabled)
            }

            scenario.recreate()

            scenario.onActivity { activity ->
                val root = activity.findViewById<ViewGroup>(android.R.id.content)
                val address = requireNotNull(findEditText(root))
                val sessionState = requireNotNull(
                    findByDescription(root, "Exam session state")
                ) as TextView
                val secureFlags = activity.window.attributes.flags

                assertTrue(sessionState.text.toString().contains("active"))
                assertFalse(address.isEnabled)
                assertTrue((secureFlags and WindowManager.LayoutParams.FLAG_SECURE) != 0)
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

    private fun findEditText(view: View): EditText? {
        if (view is EditText) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findEditText(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private fun requireButton(root: View, label: String): Button {
        fun search(view: View): Button? {
            if (view is Button && view.text.toString() == label) return view
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) {
                    search(view.getChildAt(index))?.let { return it }
                }
            }
            return null
        }
        return requireNotNull(search(root)) { "Button not found: $label" }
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

    private fun findScrollView(view: View): ScrollView? {
        if (view is ScrollView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findScrollView(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private fun isDescendant(parent: View?, target: View?): Boolean {
        if (parent == null || target == null || parent !is ViewGroup) return false
        for (index in 0 until parent.childCount) {
            val child = parent.getChildAt(index)
            if (child === target || isDescendant(child, target)) return true
        }
        return false
    }
}
