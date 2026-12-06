# ExambroDX Hybrid UI and Accessibility Implementation Plan

**Date:** 2026-12-01  
**Target:** `feature/ux-ui`  
**Status:** Jetpack Compose browser shell and Flutter Add-to-App diagnostics source are present. Eight appearance profiles are implemented and persisted. A Rust HTTPS/allowlist core and C ABI are implemented; a C++ JNI bridge routes Android navigation policy through Rust with Kotlin fallback. Native NDK/CMake packaging and the full Android/Flutter build remain CI-gated. EN/ID localization, CVD support controls, full five-tab redesign, and physical-device accessibility checks remain pending.

## 0. Implementation update — 2026-12-03

- Added `AppearanceTheme.kt`: IPS Black, AMOLED Black, Super AMOLED Black, Light, High Contrast, Black Normal, Dynamic Color System, and Follow App Default.
- Added the appearance selector to Setting and persisted the selected profile in local preferences.
- Added JVM tests for the eight-profile catalog and preference enum round-trip.
- Added `rust-core` with HTTPS parsing, exact-host allowlist validation, a C ABI, and Rust unit tests.
- Added `NativeExamUrlPolicy` plus the C++ JNI bridge. Kotlin falls back to `ExamUrlPolicy` if native libraries fail to load or the bridge call fails.
- Added Android NDK 27.2.12479018, CMake 3.22.1, cargo-ndk, and Rust cross-build wiring to Gradle/CI.
- Rust formatting, Clippy, and host tests passed in CI. The first Android attempt failed because cargo-ndk was launched from the repository root instead of the crate directory; the Gradle task now runs from `rust-core/`. Latest native verification run is being checked; do not treat the native path as device-verified yet.
- PR #2 remains open against `main`. The branch is divergent from `main`; no merge or automatic rebase has been performed.

## 1. Repository baseline verified

- Android host retains Kotlin/Java as the native authority; the browser shell now uses Jetpack Compose + Material 3 and hosts the existing Android System WebView through `AndroidView` interoperability.
- Minimum SDK is 31; compile/target SDK is 36.
- JDK target is 17; Android Gradle Plugin is 8.13.2 and Kotlin plugin is 2.2.21.
- CI pins Flutter 3.47.8 and Gradle 8.14.8 to keep the Flutter Add-to-App toolchain compatible with the existing AGP 8.13.2 and Kotlin 2.2.21 project. It runs Flutter analysis/widget tests, Android unit tests, lint, and debug APK assembly. The workflow checks `runner.debug` and emits a warning when repository-level debug logging is not enabled; full GitHub runner/step diagnostics require repository secrets or variables `ACTIONS_STEP_DEBUG=true` and `ACTIONS_RUNNER_DEBUG=true`.
- The repository currently has no committed Gradle Wrapper at `gradle/wrapper/gradle-wrapper.properties`.
- Current PR #2 is open against `main`; do not merge as part of this work.
- CI #149 was cancelled during Flutter SDK setup; bootstrap and Android build steps were skipped.
- CI #150 verified that Flutter module bootstrap, `flutter analyze`, and `flutter test` passed, but Android Gradle configuration failed because Flutter 3.50.1 requires Gradle 9.3.1 while the workflow used Gradle 8.13. The log also confirmed `runner.debug=0`.

## 2. Implemented Compose baseline

- Added the Kotlin Compose compiler plugin aligned to Kotlin 2.2.21.
- Added Compose UI, Material 3, Activity Compose, and a pinned Compose BOM.
- Migrated the primary browser chrome (address entry, navigation, status/progress, and utility actions) into a Compose screen.
- Kept the existing `android.webkit.WebView` instance and all URL allowlist, HTTPS, TLS, Safe Browsing, file-picker, and website-data logic in the native Activity.
- Embedded the WebView with `AndroidView`; this is interoperability, not a second browser engine.
- Added a polite accessibility live region for status changes and retained visible text labels for actions.
- The current CI run must pass before this migration is treated as build-verified; physical-device TalkBack, keyboard, and screen-size checks remain outstanding.

### Flutter Add-to-App baseline

- Tracked Flutter source lives in `flutter_module_source/`; `scripts/bootstrap_flutter_module.sh` generates the ignored `flutter_module/` Add-to-App module, allows Flutter project creation to initialize its generated Android wrapper, installs Dart dependencies, and verifies `.android/include_flutter.groovy` before Gradle configuration.
- The Android host links the generated `:flutter` Gradle project and launches `FlutterToolsActivity` inside the same application process/package.
- The initial raw `MethodChannel` has been replaced in source by a Pigeon-generated platform-channel contract (`ExambroHostApi` and `ExambroFlutterApi`).
- The contract carries a versioned, read-only `ExamSnapshot` containing protocol version, browser status, current URL, and allowed-host count.
- Kotlin remains authoritative; Flutter cannot change the allowlist, navigate WebView, grant permissions, or change exam lifecycle/security state.
- Pigeon 30.0.4 is a pinned Dart development dependency. The bootstrap generates Dart bindings into the generated Flutter module and Kotlin bindings under `app/build/generated/`; generated code is intentionally not committed.
- The Pigeon bridge source is committed but not yet build-verified. CI must confirm the generator CLI, generated Kotlin signatures, Flutter analysis/widget tests, Android compilation, lint, and APK assembly before the migration is considered complete.
- The host-side FlutterApi uses Pigeon's `@asyncCallback` mode so native notifications remain callback-based without adding a coroutine dependency to the Activity. The Flutter diagnostics screen uses Flutter's SDK-provided Material library directly; no third-party Material UI package is required.
- Added JVM unit coverage for snapshot field updates and normalization of missing URLs/negative host counts.
- Flutter Activity owns its engine lifecycle through Flutter's Activity embedding; Compose does not create or retain a FlutterEngine during recomposition.
- CI now bootstraps the module, runs `flutter analyze` and `flutter test`, then runs Android unit tests, lint, and debug APK assembly. Run #148 proved Flutter analysis and the widget test pass, but failed because the module wrapper was not generated. Run #149 was cancelled during Flutter SDK setup. Run #150 passed Flutter bootstrap/analyze/widget tests but failed at Gradle configuration because Flutter 3.50.1 required Gradle 9.3.1 while the workflow used 8.13. The workflow is now pinned to Flutter 3.47.8 and Gradle 8.14.8; this toolchain adjustment and Pigeon bridge are not build-verified until a debug-enabled complete Android job passes.
- Pigeon is now the bridge contract in source; the generated bindings and Android build still require a debug-enabled CI verification.

## 4. Recommended integration shape

### Compose host

Jetpack Compose becomes the primary native UI incrementally. Do not replace the working WebView/security implementation in one large rewrite. Use Compose/View interoperability to migrate one surface at a time.

### Flutter module

Use Flutter Add-to-App as a module in the existing Android host. Flutter screens and embedded regions must be able to exchange commands, events, and results with the native host.

Prefer this order of integration:
1. For a complete Flutter-owned screen, evaluate `FlutterFragment` or `FlutterActivity` first; these integrations handle more of the standard lifecycle wiring.
2. For a Flutter surface embedded inside a Compose screen, evaluate `FlutterView` hosted with Compose `AndroidView`. This is an advanced integration: the host must explicitly manage attachment, detachment, Activity lifecycle, configuration, focus, back navigation, keyboard, and plugin interactions.
3. Keep one application-owned FlutterEngine owner. Do not create or start engines from composable bodies or recomposition callbacks.
4. Make engine warm-up and retention an explicit memory/startup trade-off. Release the engine only when the owner is finished with it.

### Two-way communication contract

- Kotlin is the authoritative owner of exam/session/security state.
- Compose sends typed user intents to the native state holder.
- The native state holder forwards only approved UI commands to Flutter.
- Flutter returns typed events/results; Kotlin validates them before updating shared state.
- Prefer Pigeon-generated typed host APIs for structured request/response messages.
- Use MethodChannel for simple method calls and EventChannel only for event streams that need stream semantics.
- Define stable channel/API names, message versioning, error codes, and stream cancellation ownership.
- Flutter must not decide whether a URL, host, permission, or exam lifecycle transition is trusted.

## 5. WebView and WebAssembly

- Keep Android System WebView as the sole production browser engine.
- Do not bundle Crosswalk, GeckoView, Chrome, or a separate Chromium runtime.
- WebAssembly is web-content functionality inside the browser environment, not a native bridge and not a second engine.
- Do not infer a particular WebAssembly proposal/feature set from Android API level alone.
- Feature-detect baseline `WebAssembly` at page runtime and test representative modules against real Android System WebView providers. Test optional capabilities (such as SIMD or threads) separately when exam content actually requires them.
- Android's Jetpack JavaScriptEngine sandbox is a distinct API/path and must not be confused with the app's interactive `android.webkit.WebView`.
- Keep remote exam content untrusted. Do not expose unrestricted `addJavascriptInterface` APIs. Maintain HTTPS, exact-host navigation policy, TLS error cancellation, disabled file access, and Safe Browsing.
- For AndroidX WebKit features, use `WebViewFeature.isFeatureSupported` for the specific feature; this is not a general WASM support query.

## 6. Accessibility implementation gates

Accessibility must be tested across four surfaces: Compose, Flutter, Android Views, and WebView content.

### Compose
- Provide meaningful semantics: accessible name, role, state, action, and logical traversal.
- Mark decorative images as decorative.
- Support system font/display scaling, keyboard/D-pad focus, and TalkBack.
- Add Compose semantics tests and accessibility checks when the selected stable Compose versions support them.

### Flutter
- Provide Semantics labels, roles, states, and actions for custom widgets.
- Run Flutter widget accessibility guideline tests for target size, labels, and contrast.
- Verify TalkBack focus entry/exit between Flutter and Compose on a real Android device.

### Android Views and WebView
- Run Espresso AccessibilityChecks for native Views.
- Test WebView page content using the actual installed provider, TalkBack, keyboard navigation, zoom/text scaling, and representative exam flows.
- Do not claim that native-shell accessibility makes a third-party examination site conformant.

### Manual release checks
- TalkBack and Switch Access.
- External keyboard/D-pad focus order and visible focus.
- Large text/display scaling and zoom.
- Contrast and non-color status cues.
- Dialogs, progress announcements, errors, and recovery.
- Portrait/landscape, system insets, and low-memory recovery.
- Cross-surface focus transitions and back navigation.

Automated accessibility checks are a useful gate, not a substitute for manual assistive-technology testing or a WCAG conformance claim.

## 7. CI plan

Keep the current Android CI green and add stages only when the corresponding toolchain exists in the repository.

1. Rust formatting, Clippy, host tests, and arm64 Android cross-compilation are mandatory.
2. CMake must build the C++ JNI bridge and link the Rust shared library.
3. Android unit tests, lint, standard debug/release APK and AAB builds remain mandatory.
4. Verify the standard flavor excludes Flutter and the optional tools flavor builds separately.
5. Add Android instrumentation tests on an emulator for Compose/View/WebView integration.
6. Keep manual TalkBack/Switch Access validation as a release checklist; do not pretend it is covered by headless CI.

## 8. Implementation sequence

- [ ] Add stable Compose dependencies and Compose UI test dependencies.
- [ ] Migrate one native screen to Compose while preserving existing WebView security and navigation logic.
- [ ] Create the Flutter Add-to-App module and pin its SDK/toolchain.
- [ ] Add a lifecycle-safe FlutterEngine owner.
- [x] Implement a versioned, typed Kotlin↔Dart bridge in source using Pigeon platform channels.
- [ ] Verify Pigeon code generation and compile the generated Kotlin/Dart bindings in CI.
- [x] Remove a duplicated Dart protocol constant and use the Flutter SDK Material library instead of an unnecessary third-party UI dependency.
- [x] Align the Gradle setup step label with the configured Gradle 8.14.8 version.
- [x] Add JVM unit tests for the native bridge snapshot state.
- [ ] Add Compose↔Flutter shared-state and lifecycle tests.
- [ ] Add WebView provider diagnostics and WASM feature probes.
- [ ] Add Android instrumentation tests for actual WebView and hybrid focus behavior.
- [ ] Add Playwright web E2E and accessibility-oriented checks.
- [ ] Run manual TalkBack/Switch Access and keyboard validation before release.

## 7. Evidence and primary references

### Flutter
- [Add Flutter to an existing app](https://docs.flutter.dev/add-to-app)
- [Integrate a Flutter module into an Android project](https://docs.flutter.dev/add-to-app/android/project-setup)
- [Add a Flutter View to an Android app](https://docs.flutter.dev/add-to-app/android/add-flutter-view)
- [Platform channels](https://docs.flutter.dev/platform-integration/platform-channels)
- [Pigeon: type-safe platform channels](https://docs.flutter.dev/interop/pigeon)

### Android and Chromium
- [Compose interoperability APIs](https://developer.android.com/develop/ui/compose/migrate/interoperability-apis)
- [Using Views in Compose](https://developer.android.com/develop/ui/compose/migrate/interoperability-apis/views-in-compose)
- [Compose accessibility](https://developer.android.com/develop/ui/compose/accessibility)
- [Compose accessibility testing](https://developer.android.com/develop/ui/compose/accessibility/testing)
- [Android WebView](https://developer.android.com/reference/android/webkit/WebView)
- [WebView native bridge security risks](https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges)
- [WebView platform compatibility](https://chromium.googlesource.com/chromium/src/+/HEAD/android_webview/docs/web-platform-compatibility.md)
- [Executing JavaScript and WebAssembly](https://developer.android.com/develop/ui/views/layout/webapps/jsengine) — this documents Jetpack JavaScriptEngine and is not a blanket statement about every interactive WebView configuration.

### W3C
- [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [WCAG2Mobile guidance](https://www.w3.org/TR/wcag2mobile-22/) — informative mobile guidance; do not describe this draft note as a normative WCAG conformance standard.

### Accessibility research
- Huang, McGrew, and Bodine (2025), *Social Media Apps: A Paradigm for Examining Usability of Mobile Apps for Working-Age Adults with Mild-Moderate Cognitive Disabilities*. [DOI](https://doi.org/10.1145/3709144)
- Esposito et al. (2024), *Advancing Accessible Interfaces: Evaluation of Design Patterns and Recommendations for Users with Intellectual Disabilities*. [DOI](https://doi.org/10.1145/3696593.3696613)
- Motti (2019), *Designing emerging technologies for and with neurodiverse users*. [DOI](https://doi.org/10.1145/3328020.3353946)
- Rezae et al. (2020), *The evaluation of a mobile user interface for people on the autism spectrum: An eye movement study*. [DOI](https://doi.org/10.1016/j.ijhcs.2020.102462)

These studies inform inclusive design and evaluation priorities. They do not establish medical conclusions or certify ExambroDX.

## 10. Explicitly out of scope

- Life-sciences databases are not relevant to this Android UI/WebView engineering task and no matching connected Life Sciences database tool is available in this session.
- No medical or clinical functionality is being added to ExambroDX.
- No additional browser engine is being bundled.
- No server, account system, or cloud dependency is being introduced.
