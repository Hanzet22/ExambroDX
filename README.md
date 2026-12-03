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
| Minimum SDK | 29 (Android 10) |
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
- Five-tab native UI: Home, Setting, UA, Cr/Ip, and About.
- HTTPS-first WebView navigation with exact-host allowlisting, Safe Browsing callbacks, SSL-error cancellation, and local website-data controls.
- Encrypted `.edx` package authoring and import using AES-256-GCM, PBKDF2-HMAC-SHA256, and authenticated metadata.
- Local native exam sessions with four question types, required-question validation, and optional time limits.
- Unit tests for URL policy, exam-document validation, encrypted package round trips, wrong-password rejection, and tamper detection.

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
- Android SDK Platform 36 and Android Build Tools 36.0.0
- Gradle 8.14.8
- Flutter stable 3.47.8 only when building the optional diagnostics flavor

Run from the repository root:

```sh
gradle :app:testStandardDebugUnitTest
gradle :app:lintStandardDebug
gradle :app:assembleStandardDebug
gradle :app:assembleStandardRelease
gradle :app:bundleStandardRelease
```

The lightweight standard debug APK is generated under `app/build/outputs/apk/standard/debug/`; the optimized standard release APK is under `app/build/outputs/apk/standard/release/`. The standard flavor excludes the Flutter engine and diagnostics Activity and does not require Flutter to build. The optional `tools` flavor includes the Flutter diagnostics surface. To build it, install Flutter stable, run `bash scripts/bootstrap_flutter_module.sh`, then run `gradle -PincludeFlutterTools=true :app:assembleToolsRelease`.

GitHub Actions runs standard unit tests, lint, standard debug/release builds, the standard App Bundle, and a tools-flavor release compile. See [Android CI](docs/CI.md). CI is a validation loop, not a development stop condition.

## Documentation

- [Product specification](docs/PRODUCT_SPECIFICATION.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Accessibility and WebView security baseline](docs/ACCESSIBILITY_AND_SECURITY.md)
- [Reference research](docs/REFERENCE_RESEARCH.md)
- [Research update](docs/RESEARCH_UPDATE_2026-11-30.md)
- [Android CI](docs/CI.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)

## License

ExambroDX is licensed under the **GNU Affero General Public License v3.0 only (AGPL-3.0-only)**. See [LICENSE](LICENSE).

Third-party components retain their own licenses. Their licenses and notices must be reviewed before integration.

## Encrypted examination packages

ExambroDX uses the `.edx` extension for its native encrypted exam-package format. The initial v1 implementation uses AES-256-GCM and PBKDF2-HMAC-SHA256 password derivation. It can create encrypted packages with multiple single-choice questions, authenticate and validate imported question documents, and launch a native local exam session. Session answers are held in memory and are not uploaded or graded.

See [EDX format v1](docs/EDX_FORMAT_V1.md) for the container specification and security boundaries.
