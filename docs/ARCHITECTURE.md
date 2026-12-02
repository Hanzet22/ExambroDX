# ExambroDX Architecture

## 1. High-level structure

```text
┌─────────────────────────────────────────────────────┐
│                 Native Android App                  │
│                                                     │
│  Kotlin UI / App State                              │
│       │                                             │
│       ├── Java Android Framework Adapters           │
│       │                                             │
│       ├── Browser Host (Android System WebView)     │
│       │       ├── WebViewClient                    │
│       │       ├── WebChromeClient                  │
│       │       ├── Download Policy                  │
│       │       └── URL / Navigation Policy          │
│       │                                             │
│       └── Native Interop Facade                    │
│               ├── Rust Core (JNI/C ABI)            │
│               ├── C++ NDK Module (JNI/C ABI)       │
│               └── Go Local Module (gomobile/ABI)   │
└─────────────────────────────────────────────────────┘
                         │
                         ▼
             External examination website
             (not operated by ExambroDX)
```

## 2. Module ownership

### Android application

Owns UI, activity lifecycle, user preferences, Android permissions, intents, document picker, fullscreen presentation, and browser-host lifecycle.

### Browser host

Owns WebView configuration, navigation callbacks, page-load state, safe browsing behavior, file chooser mediation, and download policy. It must not expose arbitrary native methods to page JavaScript.

### Rust core

Candidate responsibilities: URL normalization, allowlist matching, configuration validation, and deterministic policy logic. Keep APIs small and data-oriented.

### C++ NDK module

Reserved for a measured native requirement such as a platform-independent parser or performance-critical routine. Do not create a second browser engine or duplicate Rust logic merely to use C++.

### Go module

A local package only. It must not open a listening network service. Use gomobile/bind only if the supported API surface and build process are proven compatible with the Android toolchain.

## 3. Native boundaries

- Kotlin/Java to Rust: JNI or generated bindings; prefer a narrow, versioned interface. The current JNI surface accepts only a URL and hostname list; JNI failure is fail-closed, while a missing native library uses the Kotlin policy fallback.
- Kotlin/Java to C++: Android NDK + JNI, with CMake.
- Kotlin/Java to Go: validate gomobile/bind output and supported exported types before adopting it.
- Avoid frequent tiny cross-language calls; batch data at boundaries.
- Never pass passwords, exam answers, or full page contents into native modules unless a documented product requirement exists.

## 4. Browser security model

- Allow only supported URL schemes.
- Prefer HTTPS and reject cleartext by default.
- Validate every top-level navigation and handle redirects deliberately.
- Keep JavaScript enabled only because modern exam sites require it; do not equate JavaScript support with a native bridge.
- Do not enable file access from arbitrary local paths.
- Use Android's system document picker for user-selected attachments; pass only user-granted content URIs to WebView.
- Deny camera/microphone permission requests by default; any future grant must be origin-bound, user-approved, and backed by Android runtime permissions.
- Block downloads until redirect destinations can be validated against the exact-host policy; initial-URL validation alone is insufficient.
- Handle downloads through an explicit policy and user-visible action.
- Provide a confirmation-gated local website-data clearing action.
- Clear WebView cookies, cache, and site data through a documented local control.

## 5. Focus mode

Fullscreen is a presentation feature, not a security boundary.

Screen pinning is user-controlled. Stronger Lock Task Mode requires a device configured by an authorized device owner / DPC. The app must explain the active mode and must not pretend it can universally block system navigation on unmanaged devices.

Screenshot protection can use Android window flags, but it is not a complete defense against external cameras or all device-level capture paths.

## 6. Local-only data

Persist only user preferences and explicitly necessary local state. Do not store exam credentials, answers, or browsing history as an analytics dataset. Provide a clear action to erase local browser data.

## 7. Exam integrity and privacy

ExambroDX does not implement remote proctoring or hidden behavior monitoring. Focus loss is not proof of cheating; no automated misconduct verdict or exam invalidation may be based on a device signal. Do not add biometric identification, continuous audio/video capture, keystroke biometrics, covert screen recording, or continuous behavioral profiling. Lock Task Mode and `FLAG_SECURE` are limited platform controls, not a security boundary on unmanaged devices. See [Exam integrity and privacy principles](EXAM_INTEGRITY_AND_PRIVACY.md).

## 8. Build targets

- Android minSdk: 31.
- Native ABI: arm64-v8a.
- C++: Android NDK / CMake.
- Rust: Android aarch64 target, built as a shared library for the app.
- Go: optional integration; no Go daemon or local HTTP server.
