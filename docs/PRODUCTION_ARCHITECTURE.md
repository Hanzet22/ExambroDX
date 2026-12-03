# ExambroDX Final Production Architecture

Status: **Architecture decision locked**  
Target branch: `feature/ux-ui`  
Product: standalone Android examination browser  
Minimum Android version: API 29 (Android 10); newer platform APIs require runtime capability checks.

## 1. Architecture decisions

| Layer | Technology | Production role |
|---|---|---|
| Primary Android UI | Jetpack Compose | Main native application UI |
| Hybrid UI | Flutter Add-to-App | Integrated Flutter surfaces that communicate bidirectionally with Compose |
| Web engine | Android System WebView (ASW) | Sole production browser engine |
| Web compatibility | WebAssembly (WASM) | Executes compatible examination-page modules inside the WebView browser environment |
| Native optimization | ARM64 Assembly via Android NDK | Optional native optimization only; not a WebView engine or WASM substitute |
| Compatibility UI | Android Views and XML layouts | Interoperability and legacy layout support |
| Native application/security layer | Kotlin and Java | Lifecycle, navigation policy, permissions, exam session state, WebView configuration |
| Native modules | Rust via JNI | Isolated native core functionality where justified |
| Web E2E testing | Playwright | Tests web content and supported browser engines; not a direct controller for the embedded Android WebView |
| Native UI testing | Espresso and UI Automator | Android view, activity, and system interaction tests |

## 2. Compose and Flutter interoperability

Compose is the primary Android host UI. Flutter is integrated into the same Android application using Flutter Add-to-App and a managed FlutterEngine.

The integration must support validated two-way messaging:
- Compose/Kotlin to Flutter/Dart commands.
- Flutter/Dart to Kotlin/Compose events and results.
- MethodChannel for request/response operations.
- EventChannel for event streams where appropriate.
- BasicMessageChannel for typed message exchange where appropriate.
- Kotlin StateFlow (or an equivalent single source of truth) for shared native application state.

Flutter must not become a second authority for security-sensitive state. The native Kotlin layer remains authoritative for exam lifecycle, permissions, navigation policy, and WebView security configuration.

## 3. Web runtime and security boundaries

- Android System WebView is the only browser engine shipped/used as the production engine.
- Do not bundle Crosswalk or a second browser engine.
- WebAssembly executes within the browser's security model and origin isolation.
- WASM modules do not receive unrestricted Android native access.
- Do not expose an unrestricted JavaScript interface or native bridge to examination content.
- Enforce HTTPS, host allowlisting, SSL error cancellation, and safe navigation handling.
- Detect WebView provider/version and handle unavailable or incompatible providers gracefully.
- Feature-detect WASM capabilities; do not assume identical support across all provider versions.
- Provide a controlled fallback/error state if a page requires unsupported WASM functionality.
- ARM64 Assembly is limited to native NDK modules when profiling demonstrates a justified need. It is not part of WebView's WASM execution pipeline.

## 4. UI and compatibility boundaries

- Compose owns the primary native screen structure and application navigation.
- Flutter surfaces are embedded into the same app and communicate through the defined bridge.
- Android Views/XML are compatibility and interoperability mechanisms, not a separate browser engine.
- A WebView hosted in Compose through AndroidView and a WebView declared in XML both use Android's WebView implementation.

## 5. Testing strategy

- Playwright: examination web page behavior, navigation flows, forms, and web compatibility in supported desktop browser engines.
- Android WebView instrumentation: validate the actual embedded provider on Android devices/emulators.
- Espresso: native Android UI behavior.
- UI Automator: system-level interactions and lifecycle scenarios.
- CI must separately report unit tests, lint, debug APK assembly, and relevant integration tests.

## 6. Implementation sequence

1. Repair and stabilize the current native UI baseline and CI.
2. Add Jetpack Compose and Material 3 dependencies.
3. Introduce Compose incrementally while preserving the current WebView and security implementation.
4. Integrate Flutter Add-to-App and establish FlutterEngine lifecycle ownership.
5. Implement and test the bidirectional Compose/Flutter communication bridge.
6. Establish shared state and strict message validation.
7. Add Android WebView/WASM compatibility checks and instrumentation tests.
8. Add Playwright web E2E tests and native Espresso/UI Automator coverage.
9. Evaluate Rust/JNI and ARM64 assembly only for measured native requirements.


## 8. Integration constraints

- Flutter Add-to-App is integrated as a module in the existing Kotlin host; it is not a second application.
- Prefer FlutterActivity/FlutterFragment for full Flutter-owned screens when navigation allows. Embedding FlutterView directly inside Compose is an advanced integration and requires explicit host lifecycle, attach/detach, focus, back, keyboard, and plugin handling.
- Never create FlutterEngine instances during Compose recomposition. Use an application-owned engine lifecycle manager and explicit memory-retention policy.
- Prefer Pigeon-generated typed APIs for structured Kotlin↔Dart communication. MethodChannel and EventChannel are used only with stable contracts, explicit error handling, and managed stream cancellation.
- Kotlin remains the single authority for security-sensitive state and validates all Flutter-originated messages.
- Do not assume any Android API level guarantees a fixed set of WebAssembly proposals or features in the installed WebView provider. Probe the actual features required by exam pages and test representative modules on real provider versions.
- Jetpack JavaScriptEngine is a separate API and must not be conflated with the interactive Android System WebView used by ExambroDX.
- Accessibility is evaluated across Compose, Flutter, Android Views, and loaded WebView content. Automated checks do not replace TalkBack, Switch Access, keyboard, and on-device manual testing.

## 9. Non-goals

- No server, cloud account, or mandatory authentication.
- No Crosswalk runtime.
- No second production browser engine.
- No unrestricted JavaScript/native bridge.
- No assumption that Playwright directly automates the embedded Android WebView.
- No requirement to run Compose and Flutter for every screen or every interaction.
