# ExambroDX

**A public, standalone Android exam browser.**

ExambroDX is an open-source Android application intended to provide a focused browser environment for web-based examinations.

> **Project status:** GeckoView is now the active browser renderer on this development branch. Engine lifecycle, session restoration, error-state parity, and physical-device validation remain in progress; no release APK is published yet.

## Project principles

- Public source repository; contributions and issue reports are welcome.
- Standalone Student client: no ExambroDX backend, account system, authentication service, or cloud dependency.
- Kotlin owns Android lifecycle, app state, and navigation coordination.
- Compose and Flutter + Dart are planned as distinct UI surfaces, not competing navigation owners.
- GeckoView is the active primary browser engine on this branch. No automatic Android System WebView fallback is configured.
- Native components are isolated behind explicit interfaces and added only where justified.
- HTTPS-first navigation and privacy-conscious local settings.
- No hidden telemetry, credential collection, or background exam monitoring.

## Platform targets

| Item | Target |
|---|---|
| Platform | Android |
| Minimum SDK | 29 (Android 10) |
| Compile SDK | 37 |
| Target SDK | 36 |
| Native ABI | `arm64-v8a` |
| Distribution target | Standalone APK |
| Application host | Kotlin |
| UI direction | Compose + Flutter/Dart integration planned |
| Primary browser engine | GeckoView (active on this branch) |
| Fallback browser engine | None (no silent engine switching) |
| Native code | Rust / C++ only for defined requirements |
| Go | Proctor Version boundary |
| Backend | None |
| Accounts / cloud | None |

## Current implementation

- Native Android Activity with URL entry and browser navigation controls.
- MainActivity now hosts the pinned Mozilla GeckoView Stable renderer through a dedicated Kotlin host.
- One process-scoped GeckoRuntime and an Activity-owned GeckoSession are used.
- Navigation, back/forward, progress, user-mediated file selection, deny-by-default permissions, blocked downloads, and Gecko profile data clearing are wired into the native UI.
- HTTPS-only top-level navigation policy with exact-host allowlisting.
- Local allowlist management; no ExambroDX account or server is required.
- Initial unit tests for URL parsing and allowlist decisions.

The allowlist currently applies to top-level navigation. It is not a complete browser sandbox, and external pages can still load their own subresources inside the selected engine.

## Planned capabilities

- Complete GeckoView lifecycle/session restoration and error-state parity; no automatic fallback renderer is enabled.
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
go-services/  Go Proctor Version / service boundary
docs/          Product, architecture, research, and CI documentation
scripts/       Build and maintenance helpers
```

## Development

Requirements:
- JDK 17
- Android SDK Platform 37.0 and Android Build Tools 36.0.0
- Android Gradle Plugin 9.1.1
- Gradle 9.3.1

Run from the repository root:

```sh
gradle :app:testDebugUnitTest
gradle :app:lintDebug
gradle :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions runs unit tests, lint, debug APK assembly, and the emulator crash-recovery test. See [Android CI](docs/CI.md).

## Documentation

- [Product specification](docs/PRODUCT_SPECIFICATION.md)
- [Architecture](docs/ARCHITECTURE.md)
- [GeckoView integration](docs/GECKOVIEW_INTEGRATION.md)
- [Accessibility and browser security baseline](docs/ACCESSIBILITY_AND_SECURITY.md)
- [Reference research](docs/REFERENCE_RESEARCH.md)
- [Research update](docs/RESEARCH_UPDATE_2026-11-30.md)
- [Android CI](docs/CI.md)
- [Diagnostic logs and crash reports](docs/DIAGNOSTIC_LOGS.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)

## License

ExambroDX is licensed under the **GNU Affero General Public License v3.0 only (AGPL-3.0-only)**. See [LICENSE](LICENSE).

Third-party components retain their own licenses. GeckoView is distributed under the Mozilla Public License 2.0; review and include its notices in the application distribution.
