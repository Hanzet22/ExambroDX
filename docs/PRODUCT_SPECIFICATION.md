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
| UI technology | Native Android UI: Kotlin + Java |
| Web rendering | Embedded Android System WebView component |
| Native modules | Rust + C++/NDK + Go integration only where justified |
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

Implemented in the current development branch: native browser shell, URL input and strict HTTPS policy, navigation controls including Stop, fullscreen presentation, system light/dark themes, edge-to-edge layout with system/IME insets, orientation continuity, URL-only state restoration by default with optional bounded WebView page-state restoration, Safe Browsing handling, TLS error cancellation, local allowlist, user-mediated document picker, local website-data clearing, and fail-closed Rust/Kotlin URL-policy integration.

- Native launch screen and browser screen.
- URL input and URL validation.
- HTTPS-first navigation policy.
- Back, forward, reload, and stop controls.
- Loading progress and network-error presentation.
- Android lifecycle handling, orientation/window-size continuity, and WebView renderer recovery.
- Native fullscreen presentation and WebView page-requested fullscreen custom-view handling with an Android Back exit path.
- Local preferences for user-selected settings.
- Clear browsing data / cache action.
- Safe handling of unsupported schemes and external intents.
- Graceful behavior when offline or when the WebView provider is unavailable.

### P1 — Exam compatibility

- JavaScript enabled for normal exam-site compatibility.
- File selection through Android's document picker when requested by the page and allowed by policy.
- Explicit download listener and user-visible download policy; current behavior blocks downloads until every redirect hop can be validated against the exact-host policy.
- Orientation support.
- Configurable allowed-host list stored locally.
- QR code URL import from a user-selected image, decoded locally without camera or network permission; the URL is validated and reviewed before opening.
- Camera and microphone requests are denied by default; a future grant flow must verify origin, native consent, and Android runtime permission.

### P2 — Focus and device controls

- User-confirmed Android screen-pinning request for ordinary personal devices, with an explicit exit path.
- Optional managed-device Lock Task Mode integration for devices provisioned by an authorized device owner / DPC.
- Optional screenshot protection using Android `FLAG_SECURE`, with explicit user control and documented best-effort limitations.
- Focused fullscreen mode and controlled system-bar visibility.
- User-visible explanation of which restrictions are active and which are not supported on the current device.

## 5. Security and privacy requirements

- Do not collect credentials into app-managed storage or transmit them. WebView page-state persistence is off by default; if a user explicitly enables it, Android may temporarily serialize form state in a size-capped lifecycle bundle, as disclosed in the UI and privacy notice.
- Do not inject scripts to inspect answers, form contents, or page-private data.
- Do not expose a privileged JavaScript-to-native bridge to arbitrary web content.
- Block cleartext HTTP by default; any exception must be explicit and narrowly scoped.
- Validate URL schemes and host changes.
- Handle file uploads and downloads through explicit user-facing Android flows.
- Cancel TLS errors reported by Android WebView, but do not claim independent complete X.509 certificate-chain validation; document and validate the platform dependency.
- Request no permission until a feature needs it.
- No location permission, contacts access, SMS access, call-log access, or unrelated device identifiers.
- Do not describe screenshot blocking or kiosk mode as undefeatable anti-cheat.
- Do not add face recognition, biometric scoring, continuous audio/video recording, keystroke biometrics, covert screen recording, or continuous behavioral profiling.
- Do not treat focus loss, screen-capture events, app switching, or lock-state changes as proof of cheating or automatically invalidate/submit an exam.
- Keep focus/event monitoring absent by default; any future signal must be transparent, proportionate, reviewable, and local-only by default.
- Preserve an accessible, documented exit and recovery path.
- Diagnostic output must be local-only and omit serial numbers, account identifiers, URLs, allowed hosts, and exam content; copying diagnostics requires an explicit user action.

## 6. Exam integrity and proportionate controls

ExambroDX is a focused browser, not a remote-proctoring system. Screen pinning, managed Lock Task Mode, and `FLAG_SECURE` are limited platform controls, not guarantees against circumvention. Client-side navigation checks are defense in depth; the external exam provider remains responsible for origin, authentication, and session integrity. See [Exam integrity and privacy principles](EXAM_INTEGRITY_AND_PRIVACY.md) for the evidence base and implementation rules.

## 7. Browser-engine decision

The application shell, navigation controls, settings, dialogs, and lifecycle are native Android UI.

Web-based exam pages require a browser engine. The initial implementation will use Android System WebView as an embedded rendering component. This is not a WebView wrapper: the application is a native Android product that uses WebView only to render external web documents.

A separately bundled Chromium/Gecko engine is out of scope for the first release because it would materially increase APK size, update responsibility, and security-maintenance burden.

## 8. Language responsibilities

| Language | Responsibility | Boundary |
|---|---|---|
| Kotlin | Main native UI, lifecycle, state, app orchestration | Primary Android app layer |
| Java | Android framework adapters and compatibility integration where needed | Called from Kotlin |
| Rust | Portable core logic, URL policy, deterministic parsers | Narrow JNI/C ABI |
| C++ | NDK-native component only for a concrete low-level requirement | C ABI / JNI boundary |
| Go | Small local library or utility where its standard library provides a clear benefit | gomobile or narrow native boundary; never a network server |

The presence of five languages is a project constraint, not a reason to duplicate responsibilities. Each language must have a defined purpose and tests. Do not add a language runtime to the critical path until the integration is validated.

## 9. Non-goals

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
