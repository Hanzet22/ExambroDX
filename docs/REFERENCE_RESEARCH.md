# ExambroDX Reference Research

Research snapshot: 2026-11-30.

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

Firecrawl research could not be completed because the connected account had insufficient credits at the time of the request. This snapshot therefore relies on Exa, Parallel, GitHub repository metadata, and official documentation URLs. Revalidate links and licenses before reusing third-party code.
