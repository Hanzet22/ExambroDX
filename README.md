# ExambroDX

**A public, standalone Android exam browser.**

ExambroDX is an open-source Android application intended to provide a focused browser environment for web-based examinations. It is designed as a native Android application with a browser-rendering component for exam websites.

> **Project status:** Initial repository scaffold. No APK release is available yet.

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

## Planned capabilities

- Open an exam URL supplied by the user or examination organizer.
- Browser navigation controls with clear loading and connection states.
- Native fullscreen presentation and orientation handling.
- Optional screen-pinning guidance and supported managed-device lock-task integration.
- Configurable navigation policy and optional local URL allowlist.
- Exam-compatible JavaScript and carefully scoped web permissions.
- File selection for exam attachments when the site requests it.
- Explicit download handling, with downloads disabled or restricted by policy.
- Local cache and browsing-data controls.
- Accessibility-aware native controls and readable error states.

Security features are platform-dependent. Screen pinning is user-controlled; stronger lock-task enforcement requires an appropriately provisioned device-owner / device-policy controller. Screenshot protection is best-effort and does not make a device tamper-proof.

## Repository layout

```text
android/       Native Android application and UI
rust-core/     Rust library for platform-independent core logic
cpp-engine/    C++ / Android NDK components
go-services/  Local Go library components (not a network server)
docs/          Product, architecture, and research documentation
scripts/       Build and maintenance helpers
```

## Development

The initial scaffold is being established. Build instructions will be added when the Android Gradle project and native toolchain configuration are committed.

Expected toolchain components:

- Android SDK / Build Tools
- Android NDK and CMake
- JDK and Gradle
- Rust toolchain with the Android `aarch64-linux-android` target
- Go toolchain and `golang.org/x/mobile` only if the Go integration remains justified

## Documentation

- [Product specification](docs/PRODUCT_SPECIFICATION.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Accessibility and WebView security baseline](docs/ACCESSIBILITY_AND_SECURITY.md)
- [Reference research](docs/REFERENCE_RESEARCH.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)

## License

ExambroDX is licensed under the **GNU Affero General Public License v3.0 only (AGPL-3.0-only)**. See [LICENSE](LICENSE).

Third-party components retain their own licenses. Their licenses and notices must be reviewed before integration.
