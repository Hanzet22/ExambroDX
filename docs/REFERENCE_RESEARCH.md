# ExambroDX Reference Research

Research snapshot: 2026-12-01.

This document records public reference projects and official platform documentation reviewed during initial planning. It is not an endorsement of those projects, and their code must not be copied without checking the applicable license and notices.

## 1. Exam-browser references

### vianziro/ExamBrowser-Android

- Repository: https://github.com/vianziro/ExamBrowser-Android
- Language reported by GitHub: Java.
- Public repository; repository metadata reports no declared license.
- README describes a basic Android exam browser with a web exam screen, restrictions on switching away, screenshot blocking, and swipe-to-refresh.
- Use as a historical functional reference only. Do not assume the project is maintained or that its implementation is compatible with current Android behavior.

### ImBIOS/ExamBrowser-Android

- Repository: https://github.com/ImBIOS/ExamBrowser-Android
- Language reported by GitHub: Kotlin.
- Public repository; repository metadata reports no declared license.
- README describes a basic Android exam browser.
- Use for high-level feature comparison only until its source licensing is clarified.

### nktnet1/webview-kiosk

- Repository: https://github.com/nktnet1/webview-kiosk
- Language reported by GitHub: Kotlin.
- License reported by GitHub: GNU AGPL v3.0.
- Public Android kiosk/browser project with lock-task and screen-pinning concepts, URL filtering, local settings, and local content support.
- Strong reference for kiosk application architecture and user-facing configuration.
- It is not an exam-browser implementation. Review AGPL obligations and preserve notices before adapting any code.

### screenlite/android-web-kiosk

- Repository: https://github.com/screenlite/android-web-kiosk
- Language reported by GitHub: Kotlin.
- Search results report MIT licensing; verify the current repository LICENSE before any code reuse.
- Focuses on full-screen web presentation, orientation, and kiosk-style behavior.
- Useful for generic kiosk UX, not a complete exam-security design.

## 2. Official Android documentation

- WebView guide: https://developer.android.com/guide/webapps/webview
- WebView API: https://developer.android.com/reference/android/webkit/WebView
- WebChromeClient: https://developer.android.com/reference/android/webkit/WebChromeClient
- Lock Task Mode: https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode
- Immersive mode: https://developer.android.com/training/system-ui/immersive
- Runtime permissions: https://developer.android.com/guide/topics/permissions/overview
- Storage Access Framework: https://developer.android.com/training/data-storage/shared/documents-files
- Network security configuration: https://developer.android.com/training/articles/security-config
- Android ABI guide: https://developer.android.com/ndk/guides/abis
- JNI tips: https://developer.android.com/ndk/guides/jni-tips
- WebView unsafe file inclusion: https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion
- Insecure WebView native bridges: https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges

## 3. Language integration references

- Rust Android platform support: https://doc.rust-lang.org/rustc/platform-support/android.html
- Go mobile wiki: https://go.dev/wiki/Mobile
- gomobile bind command: https://pkg.go.dev/golang.org/x/mobile/cmd/gomobile

## 4. Research conclusions

1. A native Android application can embed Android System WebView as a browser renderer without being a WebView wrapper.
2. Kiosk and exam restrictions depend on Android OS version, device ownership, and device policy. A normal app cannot universally enforce device-owner lock-task behavior.
3. `FLAG_SECURE` and immersive mode are useful platform controls, not absolute anti-cheat guarantees.
4. The exam site remains responsible for its own exam session, submissions, and server-side rules. ExambroDX does not create or host those services.
5. The five-language plan needs strict boundaries. Kotlin/Java should own Android integration; Rust and C++ should be used only behind narrow native APIs; Go should remain a small local module and must not become a server.
6. Third-party repository metadata does not replace a review of the actual LICENSE file and source notices.

## 5. Tooling limitation

The initial 2026-11-30 research snapshot could not use Firecrawl because the connected account had insufficient credits at that time. On 2026-12-01, Firecrawl developer search was available and used to verify JNI and cargo-ndk documentation; Exa and Parallel were also used for current platform references. Revalidate links and licenses before reusing third-party code.


## 6. Android WebView security literature (reviewed 2026-12-01)

The following peer-reviewed work supports the conservative WebView boundary used by ExambroDX. These studies inform risk prioritization; they do not prove that every WebView application is vulnerable.

- Nguyen & Stock, *Studying the Privacy Risks in Android WebView's Web Permission Enforcement* (2025), ACM ASIACCS. The study reports widespread permission-enforcement mistakes in its analyzed Android-app sample and demonstrates confused-deputy abuse involving camera, microphone, and location capabilities. DOI: https://doi.org/10.1145/3708821.3710821. Design consequence: deny WebView device permissions by default; require a future origin-bound native consent flow before granting any capability.
- Tiwari et al., *A Large Scale Analysis of Android-Web Hybridization* (2020), Journal of Systems and Software. The study analyzes WebView/JavaScript bridge use and reports sensitive-data flows to potentially untrusted JavaScript in a portion of analyzed apps. DOI: https://doi.org/10.48550/arXiv.2008.01725. Design consequence: ExambroDX does not expose a JavaScript-to-native bridge to external exam pages.
- Kuchhal et al., *Whatcha Lookin' At: Investigating Third-Party Web Content in Popular Android Apps* (2024), ACM Internet Measurement Conference. The study examines how Android apps embed third-party web content and discusses security and privacy implications. DOI: https://doi.org/10.1145/3646547.3688405. Design consequence: treat embedded third-party pages as untrusted content and keep native capabilities behind explicit app-controlled boundaries.

## 7. Native integration references

- jni-rs 0.22 API: https://docs.rs/jni/latest/jni/
- jni-rs `EnvUnowned` native-method boundary: https://docs.rs/jni/latest/jni/struct.EnvUnowned.html
- cargo-ndk 4.1.2 usage and environment variables: https://docs.rs/crate/cargo-ndk/latest
- Android NDK ABI guide: https://developer.android.com/ndk/guides/abis

The JNI dependency is pinned to non-yanked `jni = 0.22.4` (MSRV 1.85). The build workflow runs `cargo ndk` from the `rust-core/` package directory, sets the API level with `CARGO_NDK_PLATFORM=31`, and packages the resulting shared library under the Android `arm64-v8a` JNI library directory.


## 8. WebView navigation callback limits

- Android WebViewClient API reference: https://developer.android.com/reference/android/webkit/WebViewClient
- Android WebResourceRequest API reference: https://developer.android.com/reference/android/webkit/WebResourceRequest

The Android API documents that `shouldOverrideUrlLoading` is not called for POST requests and that `shouldInterceptRequest` is called only for the initial URL in a redirect chain. Service-worker requests require a separate Service Worker client. ExambroDX uses multiple callbacks as defense in depth but does not claim a complete network firewall; the external exam service must enforce server-side origin and session integrity.


## 9. Cross-parser enforcement at initial navigation

Android's `java.net.URI` and Rust's WHATWG `url` parser do not share an implementation. To avoid trusting a URL solely because one parser accepted it, the Android initial-load path now cross-checks the Kotlin-normalized URL with the native Rust policy against the exact canonical host derived by Kotlin. A disagreement or JNI failure rejects the initial load. This is defense in depth; the Kotlin parser remains the fallback when the native library is unavailable.


## 10. File chooser and WebView fullscreen API references

- Android `WebChromeClient.onShowFileChooser`: https://developer.android.com/reference/android/webkit/WebChromeClient#onShowFileChooser(android.webkit.WebView,android.webkit.ValueCallback,android.webkit.WebChromeClient.FileChooserParams)
- Android `WebChromeClient.FileChooserParams`: https://developer.android.com/reference/android/webkit/WebChromeClient.FileChooserParams
- Android `WebChromeClient.onShowCustomView` / `onHideCustomView`: https://developer.android.com/reference/android/webkit/WebChromeClient
- Chromium WebView fullscreen lifecycle: https://chromium.googlesource.com/chromium/src/+/HEAD/android_webview/docs/full-screen.md

Android exposes read-file, multi-file, folder, and save modes through `FileChooserParams`. ExambroDX currently supports only read-only single/multiple file selection; folder and save/write requests are cancelled. Returned URI values are treated as untrusted: only `content://` URIs with an app read grant are forwarded, and authorities owned by the app are rejected.

HTML fullscreen requests are handled through `onShowCustomView` and `onHideCustomView`. The custom view overlays the native browser controls, Android Back exits it, and the previous system-bar state is restored when it closes.


## 11. Local QR URL import

- ZXing Core 3.5.4: https://github.com/zxing/zxing/releases/tag/zxing-3.5.4
- Maven Central artifact: https://repo1.maven.org/maven2/com/google/zxing/core/3.5.4/
- ZXing Core is Apache-2.0 licensed; the full license is included under `third_party/licenses/`.

The QR feature decodes a user-selected image locally. It does not request camera permission, start a network service, or upload the image. Decoded content is treated as untrusted input: only HTTPS URLs on the supported default port are accepted, the native Rust policy is cross-checked when available, and the user must review the resulting address and press **Open**.


## 12. Managed Lock Task API

- Android `DevicePolicyManager.isLockTaskPermitted(String)`: https://developer.android.com/reference/android/app/admin/DevicePolicyManager#isLockTaskPermitted(java.lang.String)
- Android Enterprise Lock Task Mode guide: https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode

Allowlist checks belong to `DevicePolicyManager`; `ActivityManager.lockTaskModeState` reports the current state. ExambroDX uses these separate APIs to distinguish managed Lock Task Mode from user-controlled screen pinning.


## 13. WebView state preservation

- Android WebView lifecycle and state guide: https://developer.android.com/develop/ui/views/layout/webapps/managing-webview
- Android WebView state-size guidance: https://developer.android.com/develop/ui/views/layout/webapps/manage-state
- AndroidX WebViewCompat API: https://developer.android.com/reference/androidx/webkit/WebViewCompat
- AndroidX WebKit release notes: https://developer.android.com/jetpack/androidx/releases/webkit

ExambroDX uses AndroidX WebKit 1.18.0. By default it stores only the current HTTPS URL when it has no query or fragment, omitting URL-embedded tokens before reload. Users may explicitly enable `WebViewFeature.SAVE_STATE`; only then does it serialize navigation/page state with a 256 KiB cap and include forward history. If the feature is unavailable or restoration fails, the app validates the saved current URL against the exact-host policy and reloads only that permitted HTTPS URL. The opt-in warning discloses that saved page state can include form inputs. The bounded state avoids placing an unbounded WebView history into Android's shared 1 MiB saved-instance-state transaction budget.


### IDNA parser differential regression case

The Kotlin fallback uses Java's IDN implementation while Rust's `url` crate follows WHATWG URL/UTS #46 processing. The [WHATWG URL Standard IDNA algorithm](https://url.spec.whatwg.org/#idna) uses [Unicode UTS #46 nontransitional processing](https://www.unicode.org/reports/tr46/), while Java's legacy `java.net.IDN` follows IDNA2003. The sharp-S domain `faß.de` is a useful differential case: Java's legacy IDNA mapping may produce `fass.de`, while WHATWG processing produces the A-label `xn--fa-hia.de`. The initial-load Rust cross-check must reject a mismatch rather than silently broadening the exact-host allowlist. Regression tests now pin this behavior in both policy implementations.


## 14. Focus and screenshot-control APIs

- Android `WindowManager.LayoutParams.FLAG_SECURE`: https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SECURE
- Android Lock Task Mode: https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode
- Android `DevicePolicyManager.isLockTaskPermitted(String)`: https://developer.android.com/reference/android/app/admin/DevicePolicyManager#isLockTaskPermitted(java.lang.String)

The screen-capture control is opt-in and uses `FLAG_SECURE` only as a best-effort platform restriction. Managed Lock Task Mode is used only when the system reports that an administrator has allowlisted the package; otherwise `startLockTask()` requests user-controlled screen pinning.


## 15. Content URI upload boundary

- Android WebView unsafe file inclusion guidance: https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion
- Android `WebChromeClient.onShowFileChooser` API contract: https://developer.android.com/reference/android/webkit/WebChromeClient#onShowFileChooser(android.webkit.WebView,android.webkit.ValueCallback,android.webkit.WebChromeClient.FileChooserParams)
- Chromium WebView file selection implementation: https://chromium.googlesource.com/chromium/src/+/HEAD/ui/android/java/src/org/chromium/ui/base/SelectFileDialog.java

Android's `setAllowContentAccess(false)` disables direct `content://` URL loading by web content. The file chooser is a separate callback flow: the app receives a user-selected URI and returns it through `ValueCallback`. ExambroDX keeps direct content URL access disabled and validates the callback URI's scheme, read grant, and provider ownership before forwarding it. Device testing is still required to confirm uploads on supported System WebView providers.


## 8. Current WebView file/content access review (2026-12-02)

Primary references reviewed:

- Android `WebSettings`: https://developer.android.com/reference/android/webkit/WebSettings
- Android `WebChromeClient.onShowFileChooser`: https://developer.android.com/reference/android/webkit/WebChromeClient#onShowFileChooser(android.webkit.WebView,android.webkit.ValueCallback,android.webkit.WebChromeClient.FileChooserParams)
- Android WebView unsafe file inclusion: https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion
- Chromium WebView CORS and API behavior: https://chromium.googlesource.com/chromium/src/+/HEAD/android_webview/docs/cors-and-webview-api.md

The app explicitly disables `allowFileAccess`, `allowContentAccess`, `allowFileAccessFromFileURLs`, and `allowUniversalAccessFromFileURLs`. Android documents `setAllowContentAccess(false)` as preventing WebView from loading `content://` URLs from providers; Chromium's documentation describes this setting as controlling access to content-provider resources. Separately, `onShowFileChooser` is a user-initiated file-upload callback that returns one or more URIs, and Android places responsibility on the host app to validate those URIs before passing them back.

The public API documentation does not establish that the `allowContentAccess` navigation setting necessarily blocks the separate file-upload callback path in every System WebView provider version. Do not assume either compatibility or failure from the API description alone. Keep broad content access disabled by default; physically validate HTML file upload on supported Android 12+ WebView providers using the current app picker and URI-grant checks. If a real exam site fails, investigate a narrower, temporary, provider-tested design rather than globally enabling arbitrary `content://` page/resource loading.

Chromium's current WebView security guidance also warns against treating individual navigation/request callbacks as a complete security boundary. This reinforces the documented limitation that ExambroDX URL checks are defense in depth and the exam provider must enforce origin and session integrity.


## 9. Android WebView certificate-validation research (2026-12-02)

- Lee, Hur & Kwon, *Deep Dive into In-app Browsers: Uncovering Hidden Pitfalls in Certificate Validation*, ACM CCS 2025: https://doi.org/10.1145/3719027.3765215
- ACM Digital Library record: https://dl.acm.org/doi/10.1145/3719027.3765215

The study tested 115 certificate chains, including 87 non-compliant cases, against 20 popular Android/iOS apps and desktop/mobile browsers. The tested Android WebView apps accepted 67/87 (77.0%) non-compliant cases and all 17 tested non-compliant intermediate-CA chain-validation cases. The authors identify reliance on Android's system-level certificate validation path and report a cached intermediate-certificate issue disclosed to Google.

Design consequence: ExambroDX correctly cancels errors that reach `onReceivedSslError()`, but must not claim that this callback guarantees complete X.509 path validation. Keep the Android System WebView current, document the platform dependency, and validate on physical devices. Do not add certificate pinning without a separately reviewed rotation and recovery design.
