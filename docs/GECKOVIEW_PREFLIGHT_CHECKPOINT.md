# GeckoView preflight checkpoint

**Checkpoint date:** 2026-12-06  
**Status:** Artifact preflight passed; isolated APK size probe is being corrected. GeckoView is not yet a runtime dependency.  
**Current production renderer:** Android System WebView through `BrowserEngine`.

## Verified baseline

| Area | Finding | Status |
|---|---|---|
| App Java compatibility | App compiles Java/Kotlin at target 17 | Ready |
| Android baseline | ExambroDX minimum is API 29 | Ready for artifact verification |
| Stable candidate | `org.mozilla.geckoview:geckoview:161.0.20261130185826` | Candidate only |
| Artifact footprint | 238.16 MiB (249,726,578 bytes); 45 JNI libraries, 499.3 MiB uncompressed across three ABIs | APK delta still required |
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

## Latest APK probe failure and correction

On PR #26 run #5, all four APK builds completed: baseline ARM64, baseline x86_64, GeckoView-injected ARM64, and GeckoView-injected x86_64. The comparison step failed because the script required the **baseline** APK to contain a native ABI directory. The current baseline APKs legitimately contain no JNI libraries, so the check rejected an empty ABI set even though the builds themselves succeeded.

The comparison script has now been corrected:
- Baseline APKs may contain no native libraries; if they do contain JNI libraries, they must match the flavor ABI.
- GeckoView-injected APKs must contain exactly the expected ABI.
- Each injected APK must contain `libxul.so` under its expected ABI directory.
- APK size deltas are calculated only after those checks pass.

The corrected script has been committed to the existing PR #26 branch. The new CI run must confirm the report and actual size deltas; no measurements are claimed yet.

## Safe Browsing parity research

The pinned 161 API line includes `ContentBlocking.Settings` and `ContentBlocking.SafeBrowsingProvider`. These expose phishing and malware blocking categories and provider configuration, including Google provider constants. This is a native Safe Browsing surface, not merely tracking protection. Runtime behavior, selected provider/version, update behavior, offline behavior, and blocked-navigation UX still need validation.

## Implementation status — explicit

The renderer-independent `BrowserEngine` contract, WebView adapter, and MainActivity integration exist. **A GeckoView adapter has not yet been implemented.** GeckoView is not a runtime dependency, and WebView remains the production renderer.

The next implementation checkpoint is to add a GeckoView adapter behind the existing contract on a dedicated stacked draft change, after the corrected size probe provides actual packaged size evidence. The adapter must keep production selection on WebView until navigation, TLS, Safe Browsing, file picker, permissions, storage clearing, lifecycle, and crash handling have parity evidence.

## Required implementation and release gates

1. Confirm the corrected isolated ARM64/x86_64 APK-size probe and record actual size deltas.
2. Add a GeckoView adapter behind the existing `BrowserEngine` contract without changing production renderer selection.
3. Map top-level and subframe navigation separately; preserve exact-host allowlisting and reject unsupported schemes by default.
4. Map loading, history, TLS/security errors, Safe Browsing, file prompts, permissions, and lifecycle. Close all sessions before clearing GeckoView storage.
5. Run API 29/API 36 smoke tests on both ABI flavors and compare APK size against the WebView baseline.
6. Switch the production renderer only after size, security, compatibility, and parity gates pass.

- [Android Gradle Plugin 9.1 release notes](https://developer.android.com/build/releases/agp-9-1-0-release-notes)
- [AGP compileSdk API](https://developer.android.com/reference/tools/gradle-api/9.1/com/android/build/api/dsl/CompileSdkSpec)
- [GeckoView ContentBlocking.Settings](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html)
- [GeckoView SafeBrowsingProvider](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.SafeBrowsingProvider.html)
- [Mozilla GeckoView quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)

## Acceptance rule

A green compile alone is not renderer parity. Keep WebView in production until the measured size, ABI packaging, navigation policy, TLS, Safe Browsing, permissions, file handling, storage lifecycle, accessibility, and crash-recovery checks have evidence attached to the pull request.
