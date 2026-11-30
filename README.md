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

- Native Android Activity with URL entry, Open/Back/Forward/Reload/Stop controls, accessible status messages, and a scrollable controls region that preserves a separate WebView content area on compact and landscape displays.
- Optional focused fullscreen mode hides Android system bars with transient swipe-to-reveal behavior; the user can exit it at any time. This is presentation mode, not kiosk enforcement.
- Android System WebView provider availability is checked before use; provider setup failures and renderer termination produce an accessible recovery message instead of leaving a dead browser surface.
- Android System WebView configured with safer defaults.
- HTTPS-only top-level navigation policy with exact-host allowlisting; malformed DNS labels, wildcard hosts, credentials, trailing-dot names, and non-default ports are rejected.
- Local allowlist management; no ExambroDX account or server is required.
- Rust URL policy core integrated through a narrow ARM64 JNI interface, with a Kotlin fallback.
- Read-only Android Private DNS awareness; hostname resolution remains owned by Android.
- User-mediated document selection through the Activity Result API.
- WebView camera, microphone, geolocation, and popup requests are denied by default.
- Downloads are explicitly blocked in this development build; no automatic file transfer occurs.
- Unit tests cover URL parsing (including malformed DNS labels before the first load), exact-host allowlisting, DNS reporting, and exam-session state transitions.
- Android instrumentation tests cover Activity startup, scrollable-control/WebView separation, WebView security settings, and URL-policy behavior on an emulator.
- Exam sessions have explicit Idle, Active, and Ended states; ending a session requires confirmation and clears WebView cookies, cache, form data, SSL preferences, Web Storage, and cached HTTP authentication.
- Activity recreation restores the validated active-session URL/host, secure-window flag, and user-selected focus-mode state; WebView page state is reloaded rather than preserved.
- A local recovery marker detects an interrupted session on cold launch; the browser remains locked with FLAG_SECURE while WebView site data is cleared before normal use resumes.
- Android FLAG_SECURE is enabled only during an active exam session.
- The environment panel reports Android screen-pinning / managed lock-task state and, on Android 15+, the OS screen-recording visibility signal.

The allowlist currently applies to top-level navigation. It is not a complete browser sandbox, and external pages can still load their own subresources inside WebView. Downloads remain disabled until a redirect-aware, user-confirmed policy is implemented and tested.

## Planned capabilities

- Additional orientation handling and refinements to focused fullscreen presentation.
- Optional screen-pinning guidance and supported managed-device lock-task integration.
- Improved navigation policy and user-visible trust controls.
- Exam-compatible JavaScript and carefully scoped web permissions.
- File selection for exam attachments when the site requests it.
- Explicit download handling, with downloads disabled or restricted by policy.
- Local cache and browsing-data controls.
- Accessibility-aware native controls and readable error states.

Security features are platform-dependent. Screen pinning is user-controlled; stronger lock-task enforcement requires an appropriately provisioned device-owner / device-policy controller. FLAG_SECURE is a platform protection, not a guarantee against external cameras or every capture path. Android 15 recording visibility is an informational OS signal, not an integrity verdict. ExambroDX does not scan installed apps, root state, or accessibility-service inventories.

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
- Android SDK Platform 36 and Android Build Tools
- Gradle 8.13 (until a verified Gradle Wrapper is committed)

Run from the repository root:

```sh
gradle :app:testDebugUnitTest
gradle :app:lintDebug
gradle :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions runs the same unit-test, lint, and debug-APK tasks on pushes to `main`, pull requests, and manual dispatch. See [Android CI](docs/CI.md). CI is a validation loop, not a development stop condition.

## Documentation

- [Product specification](docs/PRODUCT_SPECIFICATION.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Accessibility and WebView security baseline](docs/ACCESSIBILITY_AND_SECURITY.md)
- [Reference research](docs/REFERENCE_RESEARCH.md)
- [Research update](docs/RESEARCH_UPDATE_2026-11-30.md)
- [Android CI](docs/CI.md)
- [Device validation checklist](docs/DEVICE_VALIDATION.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)

## License

ExambroDX is licensed under the **GNU Affero General Public License v3.0 only (AGPL-3.0-only)**. See [LICENSE](LICENSE).

Third-party components retain their own licenses. Their licenses and notices must be reviewed before integration.
