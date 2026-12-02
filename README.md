# ExambroDX

**A public, standalone Android exam browser.**

ExambroDX is an open-source Android application intended to provide a focused browser environment for web-based examinations. It is designed as a native Android application with a browser-rendering component for exam websites.

> **Project status:** Early implementation. The native Android shell and initial WebView navigation policy are in development; no release APK is published yet.

## Project principles

- Public source repository; contributions and issue reports are welcome.
- Standalone client application: no ExambroDX backend, account system, authentication service, or cloud dependency.
- Native Android application UI using Kotlin and Java.
- Android System WebView is used as an embedded web-content renderer; this is not a WebView-wrapped website or a web app shell.
- Native components are isolated behind explicit interfaces: Rust core, C++/NDK module, and a small Go module where a concrete use case justifies it.
- HTTPS-first navigation and privacy-conscious local settings.
- No hidden telemetry, credential collection, or background exam monitoring.

## Platform targets

| Item | Target |
|---|---|
| Platform | Android |
| Minimum SDK | 31 (Android 12) |
| Native ABI | `arm64-v8a` |
| Distribution target | Standalone APK |
| UI | Kotlin + Java, native Android |
| Web content renderer | Android System WebView |
| Native code | Rust + C++ (Android NDK) |
| Go integration | gomobile/bind or a narrow native boundary, subject to validation |
| Backend | None |
| Accounts / cloud | None |

## Current implementation

- Native Android Activity with URL entry, Back/Forward/Reload/Stop, loading progress, and readable status messages.
- Android System WebView configured with HTTPS-only exact-host top-level navigation, Safe Browsing, blocked cleartext traffic, disabled local-file/content access, and no JavaScript-to-native bridge. TLS errors surfaced by WebView are cancelled, but the app does not claim independent complete X.509 chain validation.
- Rust-first navigation policy through JNI, with Kotlin fallback when the native library is unavailable; initial URL loads are cross-checked against the Rust parser when JNI is present.
- Local exact-host allowlist management and confirmation-gated WebView data clearing.
- System light/dark themes, edge-to-edge system/IME insets, orientation continuity, URL-only Activity restoration by default (query/fragment data is omitted), with optional bounded WebView page-state restoration (256 KiB saved-state budget), and renderer recovery.
- Native fullscreen presentation plus WebView page-requested fullscreen custom views with Android Back-to-exit.
- User-confirmed Android screen pinning with managed Lock Task Mode detection when an administrator has allowlisted the app.
- Offline QR URL import from a user-selected image; the decoded HTTPS URL is validated and displayed for review before opening.
- Optional, locally persisted Android screen-capture protection (`FLAG_SECURE`) with an explicit warning that it is best-effort.
- Read-only single/multiple attachment selection through the Android system document picker; returned content URIs require an app read grant.
- Camera, microphone, and geolocation requests denied by default.
- Downloads visibly blocked until redirect-safe handling is implemented.
- Local-only device/WebView diagnostics (Android version, ABI, WebView provider, JNI availability, and security-feature status; no unique device identifiers).
- Privacy notice, terms of use, security policy, and implementation/research documentation.

## Remaining development work

- Physical-device validation on supported Android 12+ arm64 devices, including WebView-provider compatibility and file-upload behavior.
- Accessibility review with TalkBack, Switch Access, large text, external keyboard/D-pad, and landscape layouts.
- Redirect-aware downloads only if a concrete exam workflow requires them; keep downloads disabled until every redirect hop can be validated.
- Validate managed Lock Task Mode behavior on a device provisioned by an authorized device owner / DPC.
- Dependency/license review and signed release packaging after device validation.

## Repository layout

```text
android/       Native Android application notes
app/           Android application module
rust-core/     Rust library for platform-independent core logic
cpp-engine/    C++ / Android NDK components
go-services/  Local Go library components (not a network server)
docs/          Product, architecture, research, and CI documentation
scripts/       Build and maintenance helpers
```

## Development

Requirements:
- JDK 17
- Android SDK Platform 36, Android Build Tools 36.0.0, and NDK 27.2.12479018
- Stable Rust toolchain with the `aarch64-linux-android` target
- `cargo-ndk`
- Gradle 8.13 (until a verified Gradle Wrapper is committed)

Run from the repository root. Build the Rust JNI library before Gradle so the APK packages its `arm64-v8a` shared library:

```sh
cargo install cargo-ndk --locked
cd rust-core
CARGO_NDK_PLATFORM=31 cargo ndk -t arm64-v8a -o ../app/src/main/jniLibs build --release
gradle :app:testDebugUnitTest
gradle :app:lintDebug
gradle :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. When the native library is unavailable (for example, a Kotlin-only local build), ExambroDX falls back to its existing Kotlin URL policy.

GitHub Actions runs the same unit-test, lint, and debug-APK tasks on pushes to `main`, pull requests, and manual dispatch. See [Android CI](docs/CI.md). CI is a validation loop, not a development stop condition.

## Documentation

- [Product specification](docs/PRODUCT_SPECIFICATION.md)
- [Implementation status](docs/IMPLEMENTATION_STATUS.md)
- [Focus mode and screen pinning](docs/FOCUS_MODE.md)
- [Privacy notice](PRIVACY.md)
- [Terms of use](TERMS_OF_USE.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Accessibility and WebView security baseline](docs/ACCESSIBILITY_AND_SECURITY.md)
- [Reference research](docs/REFERENCE_RESEARCH.md)
- [Exam integrity and privacy principles](docs/EXAM_INTEGRITY_AND_PRIVACY.md)
- [Research update](docs/RESEARCH_UPDATE_2026-11-30.md)
- [Browser permission and download policy](docs/BROWSER_PERMISSION_AND_DOWNLOAD_POLICY.md)
- [Android CI](docs/CI.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)
- [TLS and certificate-validation limitations](docs/TLS_AND_CERTIFICATE_LIMITATIONS.md)
- [Local diagnostics and privacy](docs/DIAGNOSTICS.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md)

## License

ExambroDX is licensed under the **GNU Affero General Public License v3.0 only (AGPL-3.0-only)**. See [LICENSE](LICENSE).

Third-party components retain their own licenses. Their licenses and notices must be reviewed before integration.
