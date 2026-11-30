package org.exambrodx

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import org.exambrodx.platform.WebViewSettingsAdapter
import org.exambrodx.security.ExamOrigin
import org.exambrodx.security.ExamUrlPolicy

class MainActivity : Activity() {
    private lateinit var addressBar: EditText
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView
    private var examOrigin: ExamOrigin? = null
    private var allowedHosts: Set<String> = emptySet()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildNativeInterface()
        configureBrowser()
    }

    private fun buildNativeInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(248, 249, 252))
            setPadding(dp(12), dp(10), dp(12), dp(8))
        }
        val heading = TextView(this).apply {
            text = "ExambroDX"
            textSize = 22f
            setTextColor(Color.rgb(20, 31, 50))
            contentDescription = "ExambroDX exam browser"
        }
        root.addView(heading, matchWrap())

        addressBar = EditText(this).apply {
            hint = "https://exam.example"
            singleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            contentDescription = "Examination website address"
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    openAddress()
                    true
                } else false
            }
        }
        root.addView(addressBar, matchWrap())

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(actionButton("Open") { openAddress() }, weightedButton())
        actions.addView(actionButton("Back") {
            if (webView.canGoBack()) webView.goBack()
        }, weightedButton())
        actions.addView(actionButton("Forward") {
            if (webView.canGoForward()) webView.goForward()
        }, weightedButton())
        actions.addView(actionButton("Reload") { webView.reload() }, weightedButton())
        root.addView(actions, matchWrap())

        root.addView(actionButton("Allowed hosts") { editAllowedHosts() }, matchWrap())

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            contentDescription = "Page loading progress"
        }
        root.addView(progressBar, matchWrap())

        statusText = TextView(this).apply {
            text = "Ready. Enter an HTTPS examination URL."
            textSize = 13f
            setTextColor(Color.rgb(55, 65, 81))
            setPadding(0, dp(5), 0, dp(5))
            contentDescription = "Browser status"
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(statusText, matchWrap())

        webView = WebView(this)
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }

    private fun configureBrowser() {
        WebViewSettingsAdapter.configure(webView)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                if (!request.isForMainFrame) return false
                if (ExamUrlPolicy.allowsMainFrameNavigation(
                        request.url.toString(), allowedHosts
                    )) return false
                statusText.text = "Blocked host or insecure top-level navigation."
                Toast.makeText(
                    this@MainActivity,
                    "Host not allowlisted. Review Allowed hosts to add an exact hostname.",
                    Toast.LENGTH_LONG
                ).show()
                return true
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: android.net.http.SslError
            ) {
                handler.cancel()
                statusText.text = "Secure connection failed. Navigation was cancelled."
            }

            override fun onPageFinished(view: WebView, url: String) {
                statusText.text = "Page loaded. Exam website is hosted externally."
            }

            override fun onSafeBrowsingHit(
                view: WebView,
                request: WebResourceRequest,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
                statusText.text = "Unsafe destination blocked by Safe Browsing."
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                if (newProgress in 1..99) statusText.text = "Loading: " + newProgress + "%"
            }
        }
    }

    private fun openAddress() {
        val parsed = ExamUrlPolicy.parseInitialUrl(addressBar.text.toString())
        if (parsed == null) {
            statusText.text = "Invalid address. Use a valid HTTPS URL on the default port."
            addressBar.error = "HTTPS URL required"
            return
        }
        addressBar.error = null
        examOrigin = parsed.second
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        allowedHosts = saved.toSet() + parsed.second.host
        statusText.text = "Opening " + parsed.second.host
        webView.loadUrl(parsed.first.toString())
    }

    private fun editAllowedHosts() {
        val saved = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(ALLOWED_HOSTS_KEY, emptySet()).orEmpty()
        val editor = EditText(this).apply {
            minLines = 4
            maxLines = 8
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            hint = "login.example.com\nexam-cdn.example.com"
            setText(saved.sorted().joinToString("\n"))
            contentDescription = "Exact HTTPS hostnames, one per line"
        }
        AlertDialog.Builder(this)
            .setTitle("Allowed HTTPS hosts")
            .setMessage("Add exact hostnames only, one per line. Wildcards, URL paths, ports, and HTTP are not accepted. Only add hosts you trust for this exam.")
            .setView(editor)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val parsedHosts = editor.text.toString()
                    .lineSequence()
                    .mapNotNull(ExamUrlPolicy::parseAllowedHost)
                    .toSet()
                getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                    .putStringSet(ALLOWED_HOSTS_KEY, parsedHosts)
                    .apply()
                allowedHosts = parsedHosts + listOfNotNull(examOrigin?.host)
                statusText.text = "Saved " + parsedHosts.size + " exact allowed host(s)."
            }
            .show()
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            minHeight = dp(48)
            setOnClickListener { action() }
        }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun weightedButton() = LinearLayout.LayoutParams(
        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    @Deprecated("Use system back navigation; browser history takes priority.")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.webChromeClient = null
            webView.webViewClient = WebViewClient()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val PREFERENCES = "exambrodx_local_preferences"
        private const val ALLOWED_HOSTS_KEY = "allowed_exact_https_hosts"
    }
}
