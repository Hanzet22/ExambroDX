# ExambroDX implementation status

This document tracks the working branch without treating CI completion as product completion.

## Implemented in the current development branch

- Native Kotlin/Java Android shell with embedded Android System WebView.
- HTTPS-only initial URL parsing and exact-host top-level navigation checks as defense in depth; initial loads, navigation overrides, request interception, and page-start checks share the same Rust-first policy adapter when JNI is available. This is not a complete network firewall and external exam providers must enforce server-side origin/session rules.
- Rust URL policy crate with IDNA normalization, JNI boundary, and Kotlin fallback when the native library is not packaged.
- Kotlin URL parser aligned with Rust hostname canonicalization; initial URLs are additionally cross-checked by the native Rust policy before loading when JNI is available.
- Android NDK cross-build configuration for `arm64-v8a`.
- Back, forward, reload, Stop, visual loading progress, and TalkBack-readable browser status announcements.
- Native fullscreen presentation with transient system-bar recovery and WebView page-requested custom fullscreen views, Back-to-exit, and system-bar restoration.
- User-confirmed Android screen-pinning request with a documented exit path, plus automatic detection of administrator-allowlisted managed Lock Task Mode.
- Optional, locally persisted Android `FLAG_SECURE` screen-capture protection with explicit confirmation and documented limitations.
- System light/dark resource themes with matching status/navigation icon contrast.
- Edge-to-edge system-bar, display-cutout, and IME inset handling; orientation/window-size changes preserve the active WebView instance, and Activity recreation restores the current HTTPS URL by default only when it has no query or fragment; opt-in WebView page-state restoration is capped at 256 KiB when the provider supports it.
- TLS errors surfaced by WebView are cancelled and Safe Browsing warnings returned to safety; this does not provide independent X.509 chain validation (see `TLS_AND_CERTIFICATE_LIMITATIONS.md`).
- WebView file selection through Android's system document picker and Activity Result API; only read-only single/multiple modes are supported, and returned content URIs require an app read grant.
- Camera, microphone, and geolocation permission requests denied by default.
- Download callbacks blocked with a user-visible explanation until redirect-safe handling exists.
- Local exact-host preferences and confirmation-gated website-data clearing.
- Offline QR URL import from a user-selected image using ZXing Core; only validated HTTPS URLs are shown for review, never opened automatically.
- Local-only device/WebView diagnostics with a user-mediated copy action; the report excludes unique device identifiers, URLs, host allowlists, and exam content.
- Architecture, product, security, browser-permission, exam-integrity/privacy, and build documentation.

## Remaining before a first usable release

1. Validate the JNI shared library, WebView navigation behavior, TLS certificate-error behavior, file-upload callback with `allowContentAccess=false`, and APK on a physical Android 12+ arm64 device.
2. Finish native accessibility review with TalkBack, Switch Access, large text, keyboard navigation, and landscape use.
3. Implement redirect-aware downloads before enabling any download path; downloads remain deliberately disabled.
4. Keep camera, microphone, and geolocation denied unless a real exam workflow justifies an explicit origin-bound permission flow.
5. Validate managed Lock Task Mode behavior on a DPC-provisioned device; ExambroDX must not self-provision or bypass administrator policy.
6. Produce a signed release build only after device validation and dependency/license review.

## Intentionally deferred

- C++/NDK is reserved for a distinct low-level requirement. It must not duplicate the Rust URL policy or become a second browser engine.
- Go is reserved for a local library with a demonstrated standard-library advantage. It must not start an HTTP listener, daemon, or background server.
- Downloads and additional device permissions remain disabled until their trust boundaries are designed and implemented.

## Validation boundary

GitHub Actions provides host Rust checks and Android NDK/Gradle build feedback. It does not prove physical-device behavior, compatibility with every external exam site, kiosk enforcement on unmanaged devices, or a production release.
