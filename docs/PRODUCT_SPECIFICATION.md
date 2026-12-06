# ExambroDX — Product Specification

**Version:** 1.0  
**Status:** Baseline specification  
**Product type:** Public standalone Android exam browser

## 1. Product definition

ExambroDX is a general-purpose client application for opening and using web-based examination pages in a focused Android browser environment.

It is not an examination content platform, learning-management system, proctoring server, school identity provider, or cloud service.

## 2. Non-negotiable constraints

| Constraint | Decision |
|---|---|
| Repository visibility | Public |
| Distribution | Standalone APK target |
| Minimum Android version | API 31 / Android 12 |
| Native ABI | arm64-v8a |
| UI technology | Kotlin + Jetpack Compose; Java only for Android framework adapters where needed |
| Web rendering | Embedded Android System WebView component |
| Native modules | Rust core; C++/NDK only for a concrete justified requirement; Flutter remains an optional isolated diagnostics module |
| ExambroDX backend | None |
| ExambroDX accounts | None |
| ExambroDX authentication | None |
| ExambroDX cloud dependency | None |
| Hidden telemetry | Not permitted |

The application may connect to an examination website selected by its user or organizer. That external website is not an ExambroDX backend.

## 3. Primary user flow

1. User opens ExambroDX.
2. User enters or selects an examination URL.
3. ExambroDX validates the URL and displays a clear warning for unsupported or insecure destinations.
4. The embedded browser renderer loads the external exam website.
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
- Android lifecycle handling and state restoration where safe.
- Native fullscreen presentation.
- Local preferences for user-selected settings.
- Clear browsing data / cache action.
- Safe handling of unsupported schemes and external intents.
- Graceful behavior when offline or when the WebView provider is unavailable.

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
- Block cleartext HTTP by default; any exception must be explicit and narrowly scoped.
- Validate URL schemes and host changes.
- Handle file uploads and downloads through explicit user-facing Android flows.
- Request no permission until a feature needs it.
- No location permission, contacts access, SMS access, call-log access, or unrelated device identifiers.
- Do not describe screenshot blocking or kiosk mode as undefeatable anti-cheat.
- Preserve an accessible, documented exit and recovery path.

## 6. Browser-engine decision

The application shell, navigation controls, settings, dialogs, and lifecycle are native Android UI.

Web-based exam pages require a browser engine. The initial implementation will use Android System WebView as an embedded rendering component. This is not a WebView wrapper: the application is a native Android product that uses WebView only to render external web documents.

A separately bundled Chromium/Gecko engine is out of scope for the first release because it would materially increase APK size, update responsibility, and security-maintenance burden.

## 7. Language responsibilities

| Language | Responsibility | Boundary |
|---|---|---|
| Kotlin | Android lifecycle, platform APIs, state, app orchestration | Primary Android host layer |
| Jetpack Compose | Five-tab native UI, design system, semantics and theme | Primary UI toolkit |
| Flutter | Optional diagnostics surface in tools flavor only | Must not own exam/security state or replace the five primary tabs |
| Java | Android framework adapters and compatibility integration where needed | Called from Kotlin |
| Rust | Portable core logic, URL policy, deterministic parsers | Narrow JNI/C ABI |
| C++ | Narrow JNI bridge from Kotlin to the Rust policy C ABI; no duplicated URL-policy logic | Android NDK / CMake |


The presence of multiple technologies is not a reason to duplicate responsibilities. Kotlin and Jetpack Compose are the Student Version's primary Android stack. Flutter is isolated to optional diagnostics. Rust and C++ are adopted only behind narrow native interfaces when their concrete requirements, tests, and reproducible Android builds are ready. Golang is excluded from the Student Version and reserved for a future Proctor Version; no Go runtime or service belongs in the Student Version.

## 8. Non-goals

- Hosting exam content or storing student results.
- Providing school administration dashboards.
- Remote proctoring, face recognition, or continuous surveillance.
- Bypassing exam-site controls or defeating third-party proctoring.
- Capturing answers, passwords, or page contents.
- Device management without authorized Android enterprise provisioning.
- Guaranteeing that a personal device cannot leave the application.

## 9. Acceptance criteria for the first release

- Installs and launches on Android 12 / API 31 or later on arm64-v8a.
- Native navigation and settings work without a network connection.
- A valid HTTPS exam page can load and navigate.
- Invalid schemes and disallowed navigation are handled safely.
- The app does not require an ExambroDX account or backend.
- File selection is user-mediated and permission-scoped.
- Local data-clearing controls work.
- No unneeded sensitive permissions are declared.
- Build and dependency licenses are documented.

## 10. Native encrypted exam package (.edx)

The native Create / Import workflow uses the ExambroDX `.edx` package format. Version 1 is an encrypted ZIP payload using AES-256-GCM with PBKDF2-HMAC-SHA256 password derivation (600,000 iterations), a random 128-bit salt, a random 96-bit nonce, and a 128-bit authentication tag. The package header is authenticated as GCM additional authenticated data. The password is entered by the user and is not stored by the application.

The native authoring flow creates encrypted packages containing a structured question document. The Android importer validates the document and launches a local question session. Current v1 authoring supports single-choice questions; the schema also supports multiple-choice, true/false and short-answer content from compatible tools. Session answers are memory-only and are not uploaded or graded. See [EDX_FORMAT_V1.md](EDX_FORMAT_V1.md) for the byte-level format and constraints.
