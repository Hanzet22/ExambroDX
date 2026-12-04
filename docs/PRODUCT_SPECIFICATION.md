# ExambroDX — Product Specification

**Version:** 1.1  
**Status:** Browser-engine migration baseline  
**Product type:** Public standalone Android exam browser

## 1. Product definition

ExambroDX is a general-purpose client application for opening and using web-based examination pages in a focused Android browser environment.

It is not an examination content platform, learning-management system, school identity provider, or cloud account service. The Student application does not perform hidden proctoring or collect exam answers.

## 2. Non-negotiable constraints

| Constraint | Decision |
|---|---|
| Repository visibility | Public |
| Distribution | Standalone APK target |
| Minimum Android version | API 29 / Android 10 |
| Native ABI | arm64-v8a |
| Application host | Kotlin |
| UI direction | Native Android UI; Compose and Flutter are planned separate surfaces |
| Primary browser engine | Mozilla GeckoView (migration in progress) |
| Fallback browser engine | Android System WebView |
| ExambroDX Student backend | None |
| ExambroDX Student accounts | None |
| ExambroDX cloud dependency | None |
| Hidden telemetry | Not permitted |

The application may connect to an examination website selected by its user or organizer. That external website is not an ExambroDX backend.

## 3. Primary user flow

1. User opens ExambroDX.
2. User enters or selects an examination URL.
3. ExambroDX validates the URL and displays a clear warning for unsupported or insecure destinations.
4. The selected browser engine loads the external exam website.
5. Native controls provide supported navigation, loading, connection, and accessibility states.
6. User exits the exam browser through the configured, documented exit path.

The initial release must not require an ExambroDX account, QR-code account binding, cloud configuration, or remote activation.

## 4. Functional requirements

### P0 — First usable release

- Native launch screen and browser screen.
- URL input and URL validation.
- HTTPS-first navigation policy.
- Back, forward, reload, and stop controls.
- Loading progress and network-error presentation.
- Android lifecycle handling and safe state restoration.
- Native fullscreen presentation.
- Local preferences for user-selected settings.
- Clear website data action for the selected engine.
- Safe handling of unsupported schemes and external intents.
- Graceful behavior when offline or when the selected engine is unavailable.

### P1 — Exam compatibility

- JavaScript enabled for normal exam-site compatibility.
- File selection through Android's document picker when requested by the page and allowed by policy.
- Explicit download listener and user-visible download policy.
- Orientation support.
- Configurable allowed-host list stored locally.
- Optional QR code URL import, processed locally.
- Clear permission prompts for camera or microphone only when a legitimate exam workflow requires them.

### P2 — Focus and device controls

- Screen-pinning instructions for ordinary personal devices.
- Optional managed-device Lock Task Mode integration for devices provisioned by an authorized device owner / DPC.
- Screenshot protection using documented Android window security controls where appropriate.
- Focused fullscreen mode and controlled system-bar visibility.
- User-visible explanation of which restrictions are active and which are not supported on the current device.

## 5. Security and privacy requirements

- Do not collect, store, or transmit exam credentials through ExambroDX.
- Do not inject scripts to inspect answers, form contents, or page-private data.
- Do not expose a privileged JavaScript-to-native bridge to arbitrary web content.
- Block cleartext HTTP by default.
- Validate URL schemes and exact host changes, including redirects.
- Handle file uploads and downloads through explicit user-facing Android flows.
- Request no permission until a feature needs it.
- No location permission, contacts access, SMS access, call-log access, or unrelated device identifiers.
- Do not describe screenshot blocking or kiosk mode as undefeatable anti-cheat.
- Preserve an accessible, documented exit and recovery path.

## 6. Browser-engine decision

GeckoView is the intended primary renderer because it is a bundled, independently versioned browser engine designed for embedding in Android applications. Android System WebView remains the fallback renderer.

The migration is staged. The current Activity still uses System WebView while GeckoView's dependency, runtime/session host, and navigation-policy foundation are validated. System WebView must not be removed until GeckoView has feature parity for file selection, permissions, downloads, data clearing, accessibility, and lifecycle recovery.

Engine fallback is allowed only during startup or before an exam session begins. A running exam session must not be silently moved between engines because cookies, storage, and page state are not guaranteed to transfer.

## 7. Language responsibilities

| Language | Responsibility | Boundary |
|---|---|---|
| Kotlin | Main Android host, lifecycle, state, app orchestration | Primary Student app layer |
| Java | Android framework adapters and compatibility integration where needed | Called from Kotlin |
| Jetpack Compose | Native Android UI surfaces | Shared navigation owned by Kotlin |
| Flutter + Dart | Separate UI surfaces through Add-to-App | Versioned platform-channel contract |
| Rust | Portable core logic, URL policy, deterministic parsers | Narrow JNI/C ABI |
| C++ | NDK-native component only for a concrete low-level requirement | C ABI / JNI boundary |
| Python | Build-time intro animation and asset generation with Manim | Not embedded in the APK by default |
| C# | Role not yet assigned; no runtime dependency until a concrete requirement is approved | To be specified |
| Go | Proctor Version | Separate product/service boundary |

The presence of multiple languages is not a reason to duplicate responsibilities. Each language must have a defined purpose and tests. Do not add a language runtime to the Student app's critical path until its integration is validated.

## 8. Non-goals

- Hosting exam content or storing student results.
- Providing school administration dashboards in the Student app.
- Remote proctoring, face recognition, or continuous surveillance.
- Bypassing exam-site controls or defeating third-party proctoring.
- Capturing answers, passwords, or page contents.
- Device management without authorized Android enterprise provisioning.
- Guaranteeing that a personal device cannot leave the application.

## 9. Acceptance criteria

- Installs and launches on Android 10 / API 29 or later on arm64-v8a.
- Native navigation and settings work without a network connection.
- A valid HTTPS exam page can load and navigate.
- Invalid schemes and disallowed navigation are handled safely by either engine.
- Engine selection and fallback are visible and do not silently move an active session.
- The app does not require an ExambroDX account or backend.
- File selection is user-mediated and permission-scoped.
- Local website-data clearing works for the selected engine.
- No unneeded sensitive permissions are declared.
- Build, engine version, APK size, and dependency licenses are documented.
