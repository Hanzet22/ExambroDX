# TLS and Certificate-Validation Limitations

**Status:** Security design note  
**Applies to:** Android System WebView embedded by ExambroDX  
**Research reviewed:** 2026-12-02

## Current application behavior

ExambroDX overrides `WebViewClient.onReceivedSslError()` and calls `SslErrorHandler.cancel()`. It never calls `proceed()` and does not ask users to bypass a certificate error. Cleartext HTTP is also disabled at the application level and rejected by the HTTPS URL policy.

This is necessary behavior, but it is not a guarantee that every non-compliant certificate chain will trigger `onReceivedSslError()`. The callback only handles certificate errors surfaced by the underlying WebView/platform validation path.

## Relevant research

Lee, Hur, and Kwon, *Deep Dive into In-app Browsers: Uncovering Hidden Pitfalls in Certificate Validation*, ACM CCS 2025, DOI: https://doi.org/10.1145/3719027.3765215.

The authors evaluated 115 crafted certificate chains, including 87 non-compliant chains, against 20 popular Android and iOS apps plus desktop/mobile browsers. In the tested Android WebView apps, 67 of 87 non-compliant cases (77.0%) were accepted. All 17 tested non-compliant intermediate-CA chain-validation cases were accepted. The paper attributes the observed behavior to Android WebView relying on the system-level certificate-validation handler and reports a cached-intermediate certificate-chain issue disclosed to Google.

These findings apply to the apps, platform versions, and test cases in that study. They do not establish that every Android device, WebView provider release, certificate chain, or ExambroDX build will behave identically. They do establish that an app must not assume its SSL-error callback is a complete independent X.509 validation engine.

## ExambroDX decisions

1. Never call `SslErrorHandler.proceed()` or provide a user-facing bypass for TLS certificate errors.
2. Keep Android System WebView and Android security updates current on supported devices.
3. Do not claim that ExambroDX performs complete independent X.509 path validation or certificate revocation/Certificate Transparency verification.
4. Do not add certificate pinning as a quick patch. Pinning introduces certificate rotation, backup-key, CDN, and provider-operational risks and requires a separately reviewed lifecycle design.
5. The external examination provider remains responsible for correctly configured HTTPS, certificate issuance and renewal, origin authentication, and session integrity.
6. Validate the behavior of the current Android 12+ device and System WebView provider against a controlled, non-production certificate test suite before release. Record OS build, WebView package/version, and observed callback behavior.
7. Keep the limitation visible in security documentation. A passing build or a successful TLS callback test is not proof of complete certificate-chain conformance.

## What the application can honestly claim

- It rejects HTTP at the app URL-policy layer.
- It cancels certificate errors that Android WebView reports through `onReceivedSslError()`.
- It does not provide an independent certificate-chain validation implementation.
- Its WebView security posture depends partly on the Android OS and installed System WebView provider.

## References

- Android `WebViewClient.onReceivedSslError`: https://developer.android.com/reference/android/webkit/WebViewClient#onReceivedSslError(android.webkit.WebView,android.webkit.SslErrorHandler,android.net.http.SslError)
- Android WebView management and Safe Browsing: https://developer.android.com/develop/ui/views/layout/webapps/managing-webview
- Lee, Hur & Kwon (2025), ACM CCS: https://doi.org/10.1145/3719027.3765215
