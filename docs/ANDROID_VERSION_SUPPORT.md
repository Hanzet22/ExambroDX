# Android Version Support Audit (API 29 → API 36+)

Target: `minSdk 29` (Android 10), `compileSdk 37`, `targetSdk 36`, per
`app/build.gradle.kts`. This matrix covers every ExambroDX runtime feature
that behaves differently across Android 10 through Android 16 and later.

## Version matrix

| Capability | Min API | Android 10 (29) | Android 11 (30) | Android 12 (31) | 12L/13 (32/33) | 14–16 (34–36) | Notes |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Core browser (System WebView) | 29 | OK | OK | OK | OK | OK | WebView is updatable via Play; policy is version-independent |
| Exam URL policy (Kotlin) | 29 | OK | OK | OK | OK | OK | Pure Kotlin, no API deps |
| Rust URL policy (`NativeExamUrlPolicy`, arm64-v8a) | 29 | OK | OK | OK | OK | OK | 16 KB page-size compliance required for API 35+ devices — verify in release CI |
| `.edx` packages (AES-256-GCM) | 29 | OK | OK | OK | OK | OK | `javax.crypto`, stable since API 21 |
| CameraX QR scanner | 29 | OK | OK | OK | OK | OK | CameraX supports API 21+ |
| Screen pinning (`startLockTask`, non-owner) | 29 | OK | OK | OK | OK | OK | Exit UX differences are system-side |
| Touch filtering (`filterTouchesWhenObscured`) | 29 | OK | OK | OK | OK | OK | |
| Overlay hiding (`setHideOverlayWindows`) | **31** | Skipped | Skipped | OK | OK | OK | Guarded by `Build.VERSION.SDK_INT >= 31` |
| Dynamic Color (`dynamicLightColorScheme`/dark) | **31** | Skipped | Skipped | OK | OK | OK | Appearance profile falls back to static schemes |
| Per-app language preferences (system) | **33** | n/a | n/a | n/a | OK | OK | ExambroDX ships its own in-app language switcher, so no gap |
| Recents screenshot suppression (`setRecentsScreenshotEnabled`) | **33** | Skipped | Skipped | Skipped | OK | OK | Optional hardening; `FLAG_SECURE` covers 29+ |
| Predictive back | **33+** | Opt-in | Opt-in | Opt-in | OK | OK | `android:enableOnBackInvokedCallback` not set; back behavior unchanged |
| 16 KB memory pages | **35+ devices** | n/a | n/a | n/a | n/a | OK | Only relevant to the Rust `.so`; CI device flavor must link with 16 KB-aligned NDK |
| Scoped-storage document save (`.edx` export) | 29 | OK | OK | OK | OK | OK | Uses `CreateDocument` SAF, no storage permission |

## Findings

1. **No blocker for Android 10.** Every core feature (browser, policy, `.edx`,
   scanner, pinning) is API-29-safe. Features that need 31/33 are guarded and
   degrade silently.
2. **API 31 guards** (`setHideOverlayWindows`, dynamic color) exist in
   `AppearanceTheme.kt` / `ObscuredTouchPolicy.kt` paths and must keep their
   `SDK_INT` checks.
3. **API 33+ optional hardening** — `setRecentsScreenshotEnabled(false)` on the
   exam session window is a candidate follow-up; `FLAG_SECURE` already covers
   screenshots on all supported versions.
4. **Android 16 / "16 or later"** — API 36 requires 16 KB page-aligned native
   libraries. The device flavor's Rust JNI libs (`libexambrodx_policy_core`,
   `libexambrodx_policy_bridge`) must be linked with a 16 KB-compatible NDK
   toolchain or the app will crash on 16 KB devices. This belongs in the
   release CI checklist.
5. **targetSdk 36 with compileSdk 37** matches Play Store requirements for
   2025+ submissions; no deprecated API usage was found in the touched code
   paths (SAF, CameraX, Compose, GeckoView CI flavor).
