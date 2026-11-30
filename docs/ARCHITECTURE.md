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

Owns UI, activity lifecycle, user preferences, Android permissions, intents, document picker, fullscreen presentation, browser-host lifecycle, and the in-memory exam-session state machine. Exam sessions transition from Idle to Active to Ended; a new session requires an explicit reset after ending. During Android Activity recreation, an active session restores its validated HTTPS exam URL and host from saved-instance state, re-applies FLAG_SECURE, and reloads the page. A pending end-session cleanup is resumed. A synchronous local recovery marker is written before an exam session is considered started. If that marker exists but saved Activity state does not restore a valid active session or a pending cleanup, the app fails closed: FLAG_SECURE remains enabled, browser controls stay locked, and WebView site data is cleared before the marker is removed and the browser unlocks. If marker removal fails, the browser remains locked for a retry. This is best-effort recovery for abrupt process termination; it does not guarantee recovery from device storage failure, force-stop timing, or every OS/provider failure, and it does not preserve WebView navigation/form state.

### Android system DNS

All hostname resolution is delegated to Android's system networking stack and
Android System WebView. The app observes the active network's `LinkProperties`
only to report Private DNS status to the user. It must not replace the system
resolver, hard-code public DNS, or send its own plaintext DNS requests. When
Private DNS is active, Android's resolver is responsible for applying strict or
opportunistic encrypted DNS behavior. Network changes are observed with a
lifecycle-bound `ConnectivityManager.NetworkCallback`.

### Browser host

Owns WebView provider availability checks, configuration, navigation callbacks, Stop/loading state, safe browsing behavior, file chooser mediation, download policy, and renderer-failure recovery. If the provider is absent or the renderer terminates, the app replaces the dead browser surface with an accessible recovery state. It must not expose arbitrary native methods to page JavaScript.

The user may explicitly enter an initial HTTPS exam URL. That exact origin is admitted for the current browsing flow; additional top-level destinations must match locally configured exact hostnames. Hostname validation rejects wildcards, credentials, non-default ports, trailing dots, malformed DNS labels, and non-ASCII hostname labels (IDN destinations must be entered as their ASCII punycode form). This is a top-level navigation policy only: WebView subresources remain subject to the browser engine and remote page behavior, so the allowlist is not a complete network sandbox.

### Rust core

Owns deterministic HTTPS URL parsing, exact-host allowlist matching, and top-level navigation policy. The Android ARM64 shared library is called through a narrow JNI facade. Kotlin retains a fallback implementation if native loading fails. The Rust module never performs DNS or network I/O.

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
- Use Android's system document picker for user-selected attachments; pass only user-granted content URIs to WebView.
- Deny WebView camera, microphone, geolocation, and popup-window requests by default.
- Keep downloads disabled until a redirect-aware, exact-host, user-confirmed flow is implemented.
- Provide a confirmation-gated local website-data clearing action.
- Starting a session locks address and allowlist editing. Ending a session stops navigation, clears the current document, and clears WebView cookies, cache, form data, SSL preferences, and site storage. The local allowlist remains available for the next session.
- Clear WebView cookies, cache, and site data through a documented local control.

## 5. Focus mode

Fullscreen is a presentation feature, not a security boundary. The optional focused-fullscreen toggle hides Android system bars using `WindowInsetsController` with transient swipe-to-reveal behavior; the user can exit it from the native UI. Its state is restored across Activity recreation. It does not start Lock Task Mode or block Android system navigation.

Screen pinning is user-controlled. Stronger Lock Task Mode requires a device configured by an authorized device owner / DPC. The app must explain the active mode and must not pretend it can universally block system navigation on unmanaged devices.

During an active exam session the native shell enables FLAG_SECURE and clears it only after session cleanup. On Android 15+ it registers WindowManager.addScreenRecordingCallback while the session is active. It reports ActivityManager.lockTaskModeState as a read-only distinction between standard mode, user screen pinning, and managed Lock Task Mode.

These signals are informational, not a device-integrity verdict. Screen-recording visibility does not identify the recorder or prove that recording is absent. Managed Lock Task Mode still requires authorized DPC/device-owner provisioning. The app does not enumerate installed apps or accessibility services, inspect answers, or save a behavioral event history.

FLAG_SECURE is not a complete defense against external cameras or every device-level capture path.

## 6. Local-only data

Persist only user preferences and explicitly necessary local state. Do not store exam credentials, answers, or browsing history as an analytics dataset. Provide a clear action to erase local browser data.

## 7. Build targets

- Android minSdk: 31.
- Native ABI: arm64-v8a.
- C++: Android NDK / CMake.
- Rust: Android aarch64 target, built as a shared library for the app.
- Go: optional integration; no Go daemon or local HTTP server.

### WebView failure recovery

The app checks the current Android System WebView provider before creating the browser surface and catches provider/configuration failures. A `WebViewClient.onRenderProcessGone` callback removes and destroys the unusable WebView and displays an accessible fallback message. This is renderer recovery, not a guarantee that all page state can be recovered; the user may need to restart the app or reopen the external exam site.
