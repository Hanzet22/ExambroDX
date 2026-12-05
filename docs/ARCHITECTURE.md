# ExambroDX Architecture

## 1. High-level structure

```text
┌─────────────────────────────────────────────────────┐
│                 Native Android App                  │
│                                                     │
│  Kotlin UI / App State                              │
│       │                                             │
│       ├── BrowserEngine contract                    │
│       │       ├── WebView adapter (current)         │
│       │       └── GeckoView adapter (planned)       │
│       │                                             │
│       ├── Renderer-independent URL / host policy    │
│       └── Native Interop Facade                     │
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

Owns UI, Activity lifecycle, user preferences, Android permissions, intents, document picker, fullscreen presentation, and browser-host lifecycle. It should depend on the `BrowserEngine` contract rather than a concrete renderer.

### Browser engine boundary

`app/src/main/java/org/exambrodx/browser/BrowserEngine.kt` defines the renderer-independent surface and event contract. It covers navigation decisions, loading state, page errors, TLS/Safe Browsing signals, file chooser requests, history controls, website-data clearing, and lifecycle release.

The contract is an architectural seam, not a claim that the migration is complete. The current `MainActivity` still configures and calls Android System WebView directly. The next step is to move those callbacks and operations into a WebView adapter, then make the Activity consume only `BrowserEngine`. GeckoView will implement the same contract only after callback semantics and security behavior have been mapped and tested.

### Rust core

Candidate responsibilities: URL normalization, allowlist matching, configuration validation, and deterministic policy logic. Keep APIs small and data-oriented.

### C++ NDK module

Reserved for a measured native requirement such as a platform-independent parser or performance-critical routine. Do not create a second browser engine or duplicate Rust logic merely to use C++.

### Go module

A local package only. It must not open a listening network service. Use gomobile/bind only if the supported API surface and build process are proven compatible with the Android toolchain.

## 3. Native boundaries

- Kotlin/Java to Rust: JNI or generated bindings; prefer a narrow, versioned interface.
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
- Use Android's system document picker for user-selected attachments; pass only user-granted content URIs to the renderer.
- Mediate camera/microphone permission requests through native UI and deny by default.
- Handle downloads through an explicit policy and user-visible action.
- Provide a confirmation-gated local website-data clearing action.
- Keep website-data clearing behavior explicit and renderer-specific behind the engine contract.

## 5. Focus mode

Fullscreen is a presentation feature, not a security boundary.

Screen pinning is user-controlled. Stronger Lock Task Mode requires a device configured by an authorized device owner / DPC. The app must explain the active mode and must not pretend it can universally block system navigation on unmanaged devices.

Screenshot protection can use Android window flags, but it is not a complete defense against external cameras or all device-level capture paths.

## 6. Local-only data

Persist only user preferences and explicitly necessary local state. Do not store exam credentials, answers, or browsing history as an analytics dataset. Provide a clear action to erase local browser data.

## 7. Build targets

- Android minSdk: 29 (Android 10).
- Native ABI: arm64-v8a.
- C++: Android NDK / CMake.
- Rust: Android aarch64 target, built as a shared library for the app.
- Go: optional integration; no Go daemon or local HTTP server.
