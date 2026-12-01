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

- Native Android Activity with URL entry and browser navigation controls.
- Android System WebView configured with safer defaults.
- HTTPS-only top-level navigation policy with exact-host allowlisting.
- Local allowlist management; no ExambroDX account or server is required.
- System document picker for user-selected attachments; camera/microphone WebView permissions denied by default.
- Downloads visibly blocked until redirect-safe handling is implemented.
- Initial unit tests for URL parsing and allowlist decisions.

The allowlist currently applies to top-level navigation. It is not a complete browser sandbox, and external pages can still load their own subresources inside WebView.

## Planned capabilities

- Native fullscreen presentation and orientation handling.
- Optional screen-pinning guidance and supported managed-device lock-task integration.
- Improved navigation policy and user-visible trust controls.
- Exam-compatible JavaScript and carefully scoped web permissions.
- File selection for exam attachments when the site requests it.
- Explicit download handling, with downloads disabled or restricted by policy.
- Local cache and browsing-data controls.
- Accessibility-aware native controls and readable error states.

Security features are platform-dependent. Screen pinning is user-controlled; stronger lock-task enforcement requires an appropriately provisioned device-owner / device-policy controller. Screenshot protection is best-effort and does not make a device tamper-proof.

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
- [Research update](docs/RESEARCH_UPDATE_2026-11-30.md)
- [Browser permission and download policy](docs/BROWSER_PERMISSION_AND_DOWNLOAD_POLICY.md)
- [Android CI](docs/CI.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)

## License

ExambroDX is licensed under the **GNU Affero General Public License v3.0 only (AGPL-3.0-only)**. See [LICENSE](LICENSE).

Third-party components retain their own licenses. Their licenses and notices must be reviewed before integration.
