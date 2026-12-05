# GeckoView preflight checkpoint

**Checkpoint date:** 2026-12-06  
**Status:** Artifact preflight, corrected APK-size comparison, ARM64/x86_64 build, ABI isolation, and API 29/API 36 x86_64 crash-recovery smoke tests passed. GeckoView remains CI-only; the shipping ARM64 device flavor remains WebView-only.  
**Current production renderer:** Android System WebView through `BrowserEngine`.

## Verified baseline

| Area | Finding | Status |
|---|---|---|
| App Java compatibility | App compiles Java/Kotlin at target 17 | Ready |
| Android baseline | ExambroDX minimum is API 29 | Ready for artifact verification |
| Stable artifact | `org.mozilla.geckoview:geckoview:161.0.20261130185826` | Pinned in CI-only flavor |
| Artifact footprint | AAR is 238.16 MiB; ARM64 baseline APK 12.40 MiB; ARM64 with GeckoView 211.34 MiB | +198.94 MiB on ARM64; CI-only packaging |
| Runtime model | One process-lifetime `GeckoRuntime`, explicit `GeckoSession` objects, and `GeckoView` display | Architecture confirmed |
| Navigation | Top-level and subframe navigation delegates; back/forward capability callbacks | API mapping available |
| Data clearing | `StorageController.clearData` requires sessions to be closed first | Lifecycle requirement |
| File selection | `PromptDelegate.onFilePrompt` can return Android-selected content URIs | API mapping available |
| Security errors | `WebRequestError` distinguishes security-category failures, including certificate and SSL errors | Must fail closed |
| Safe Browsing API | `ContentBlocking.Settings` exposes phishing/malware categories and configurable providers | API available; runtime policy validation required |
| ABI/minSdk | AAR minSdk 26; native ABIs arm64-v8a, x86_64, armeabi-v7a | Compatible with API 29 and required ABI availability |

## Verified artifact report

- Exact artifact: `org.mozilla.geckoview:geckoview:161.0.20261130185826`.
- AAR: **238.16 MiB** (249,726,578 bytes).
- Manifest `minSdkVersion`: **26**.
- Native ABI directories: `arm64-v8a`, `x86_64`, and `armeabi-v7a`; 45 JNI libraries and 499.3 MiB total uncompressed native payload across all three ABIs.
- Manifest permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, and `MODIFY_AUDIO_SETTINGS`.
- POM lists 14 direct dependencies. Their resolved versions require compatibility review.
- Artifact-only preflight: **PASS**.

## Toolchain and compile-classpath corrections

GeckoView 161 and its resolved `androidx.core:core/core-ktx:1.19.1` require compileSdk 37 and AGP 9.1.0 or newer. The project moved to AGP 9.1.1, Gradle 9.3.1, and compileSdk 37.0 while retaining minSdk 29 and targetSdk 36. Android CI and artifact preflight pass on this toolchain.

The first post-upgrade injected build then exposed Kotlin stdlib 2.4.21 metadata that the AGP built-in Kotlin compiler 2.2.0 could not read. The size-probe-only Gradle init script now aligns the injected app compile classpath to Kotlin stdlib 2.2.0; runtime classpaths remain unchanged. This does not add GeckoView to production dependencies.

## APK probe result and correction

The first corrected size-probe run exposed a validator bug: the baseline CI APK legitimately contains its declared `x86_64` native ABI, but the baseline condition rejected that valid set. The validator was corrected to accept an empty baseline or the flavor's declared ABI, while requiring GeckoView-injected APKs to contain exactly the expected ABI and `libxul.so`.

The successful corrected report records:
- ARM64 WebView baseline: **12.40 MiB**.
- ARM64 with GeckoView injected: **211.34 MiB**.
- ARM64 incremental GeckoView payload: **+198.94 MiB (+1604.74%)**.
- The x86_64 CI flavor already includes GeckoView: **229.55 MiB** before and after probe injection. Its zero incremental delta is expected because GeckoView is already a declared CI dependency, not because GeckoView is small.

This confirms why GeckoView must remain excluded from the shipping ARM64 flavor.

## Emulator recovery harness

The emulator harness now retries recovery-dialog, diagnostic-viewer, and post-Continue hierarchy capture instead of assuming the Activity is fully drawn after a fixed sleep. It clears the remote and local XML before each attempt so a stale hierarchy cannot satisfy a later UI assertion.

## Safe Browsing parity research

The pinned 161 API line includes `ContentBlocking.Settings` and `ContentBlocking.SafeBrowsingProvider`. These expose phishing and malware blocking categories and provider configuration, including Google provider constants. This is a native Safe Browsing surface, not merely tracking protection. Runtime behavior, selected provider/version, update behavior, offline behavior, and blocked-navigation UX still need validation.

## Implementation status — explicit

The renderer-independent `BrowserEngine` contract, WebView adapter, and MainActivity integration exist. The GeckoView adapter is implemented under `src/ci`; `src/device` selects WebView. The GeckoView dependency and adapter are excluded from the shipping ARM64 device APK.

The next checkpoint is feature-parity validation for navigation, TLS, Safe Browsing, file picker, default-deny permissions, storage clearing, lifecycle, accessibility, and crash handling. The adapter must keep production selection on WebView until those checks and a deliberate APK-size acceptance decision have evidence.

## Required implementation and release gates

1. **Passed:** corrected isolated ARM64/x86_64 APK-size probe and measured deltas.
2. **Passed:** API 29/API 36 x86_64 crash-recovery smoke tests using the GeckoView CI flavor.
3. **Pending:** validate navigation, TLS/security errors, Safe Browsing, file prompts, default-deny permissions, and storage/session lifecycle against production parity requirements.
4. **Passed:** ARM64 device flavor is WebView-only and ABI verification excludes GeckoView from the shipping APK.
5. Switch the production renderer only after the remaining size, security, compatibility, accessibility, and parity gates pass.

- [Android Gradle Plugin 9.1 release notes](https://developer.android.com/build/releases/agp-9-1-0-release-notes)
- [AGP compileSdk API](https://developer.android.com/reference/tools/gradle-api/9.1/com/android/build/api/dsl/CompileSdkSpec)
- [GeckoView ContentBlocking.Settings](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html)
- [GeckoView SafeBrowsingProvider](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.SafeBrowsingProvider.html)
- [Mozilla GeckoView quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)

## Acceptance rule

A green compile alone is not renderer parity. Keep WebView in production until the measured size, ABI packaging, navigation policy, TLS, Safe Browsing, permissions, file handling, storage lifecycle, accessibility, and crash-recovery checks have evidence attached to the pull request.

The emulator recovery harness uses bounded hierarchy retries for the recovery title, diagnostic viewer, Continue action, and post-Continue Logs screen. Each attempt clears the remote and local XML first to prevent stale hierarchy reuse.

The harness also recognizes the Android launcher `isn't responding` dialog and selects `Wait` before retrying the requested app UI label; this keeps a transient launcher ANR from being misclassified as an ExambroDX crash.
