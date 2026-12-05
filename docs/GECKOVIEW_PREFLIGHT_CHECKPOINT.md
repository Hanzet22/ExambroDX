# GeckoView preflight checkpoint

**Checkpoint date:** 2026-12-05  
**Status:** Research and integration gate recorded; GeckoView is not yet a runtime dependency.  
**Current production renderer:** Android System WebView through `BrowserEngine`.

## Verified baseline

| Area | Finding | Status |
|---|---|---|
| App Java compatibility | App already compiles Java/Kotlin at target 17 | Ready |
| Android baseline | ExambroDX minimum is API 29 | Ready for artifact verification |
| Stable candidate | Mozilla Maven publishes `org.mozilla.geckoview:geckoview:161.0.20261130185826`; its POM points to the Mozilla release repository | Candidate only |
| Artifact footprint | CI measured 238.16 MiB (249,726,578 bytes); 45 JNI libraries, 499.3 MiB uncompressed across three ABIs | Size risk; APK delta probe required |
| Runtime model | One process-lifetime `GeckoRuntime`, one or more explicit `GeckoSession` objects, and a `GeckoView` display | Architecture confirmed |
| Navigation | GeckoView exposes top-level and subframe navigation delegates and back/forward capability callbacks | API mapping available |
| Data clearing | `StorageController.clearData` requires sessions to be closed first | Lifecycle requirement |
| File selection | `PromptDelegate.onFilePrompt` can return a prompt response from Android-selected content URIs | API mapping available |
| Security errors | `WebRequestError` distinguishes security-category failures, including certificate and SSL errors | Must fail closed |
| Safe Browsing API | GeckoView `ContentBlocking.Settings` exposes phishing/malware categories and configurable Safe Browsing providers, including Google defaults | API available; policy/runtime validation still required |
| ABI/minSdk | CI inspected the exact Stable AAR: minSdk 26; native ABIs arm64-v8a, x86_64, armeabi-v7a | Pass for API 29 and required ABI availability |

## Verified artifact report (CI)

- Exact artifact: `org.mozilla.geckoview:geckoview:161.0.20261130185826`.
- AAR: **238.16 MiB** (249,726,578 bytes).
- Manifest `minSdkVersion`: **26**, compatible with the app API 29 floor.
- Native ABI directories: `arm64-v8a`, `x86_64`, and `armeabi-v7a`; 45 JNI libraries and 499.3 MiB total uncompressed native payload across all three ABIs.
- Manifest permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, and `MODIFY_AUDIO_SETTINGS`.
- POM lists 14 direct dependencies (Kotlin stdlib, AndroidX, Google Play Services FIDO, SnakeYAML, and Media3). Their resolved versions need review for app compatibility.
- Artifact-only preflight: **PASS**.

## Build-toolchain blocker found by APK probe

The first isolated APK probe correctly stopped at AAR metadata validation. GeckoView 161 and its resolved `androidx.core:core-ktx/core:1.19.1` require `compileSdk` 37 and AGP 9.1.0 or newer. Android publishes the platform package as `platforms;android-37.0`, so the build uses AGP's minor-level DSL (`compileSdk { version = release(37) { minorApiLevel = 0 } }`) rather than the ambiguous integer-only form. ExambroDX was still on compileSdk 36 / AGP 8.13.2 / Gradle 8.13. The dependency itself did not fail to download; the project toolchain was below the library metadata requirement.

A follow-up compatibility branch upgrades the build toolchain to AGP 9.1.1, Gradle 9.3.1, and compileSdk 37.0, while keeping `minSdk` 29 and `targetSdk` 36. It also migrates Kotlin compilation to AGP built-in Kotlin and the typed `compilerOptions` DSL. Android CI and the artifact preflight pass on this toolchain.

The first post-upgrade APK probe then built the baseline ARM64/x86_64 APKs successfully, but the GeckoView-injected build failed during Kotlin compilation: GeckoView's POM selected Kotlin stdlib 2.4.21, while the AGP 9.1 built-in Kotlin compiler in this project reads metadata only through 2.3.0 (compiler 2.2.0). This is a compile-classpath metadata mismatch, not a GeckoView API error or runtime crash.

A follow-up probe-only patch pins `org.jetbrains.kotlin:kotlin-stdlib` to 2.2.0 on the injected app compile classpaths only. The runtime classpaths are intentionally not rewritten, so the APK measurement still retains GeckoView's resolved runtime dependency graph. This change is isolated to the Gradle init script used by the size-probe workflow; it does not alter application build files or production dependencies. The probe must pass before reporting an APK delta.

## Safe Browsing parity research

The pinned 161 API line includes `ContentBlocking.Settings` and `ContentBlocking.SafeBrowsingProvider`. The settings expose phishing and malware blocking categories, provider configuration, and the built-in Google legacy/current/V5 provider constants. This is a native Safe Browsing surface, not merely tracking protection. The migration can therefore map WebView unsafe-resource handling to GeckoView content-blocking events, but the selected provider/version, update behavior, offline behavior, and blocked-navigation UX still require runtime tests.

## Why the dependency is not added yet

The candidate AAR is reported at approximately 238.2 MB before APK packaging and ABI filtering. Adding it immediately would introduce a large binary and transitive dependency surface before the project has measured the actual ARM64 APK delta, checked the x86_64 CI package, and verified the AAR's manifest and native libraries. A dependency-only commit would therefore make the project heavier without proving the renderer can safely replace WebView.

This is a deliberate staging decision, not a cancellation of GeckoView migration. Keep the current WebView implementation operational while the preflight gate is closed.

## Automated artifact-only preflight

The follow-up branch adds `.github/workflows/geckoview-artifact-preflight.yml` and `scripts/ci/inspect-geckoview-aar.py`. The workflow downloads the pinned Stable POM/AAR without adding GeckoView to the application classpath. It records manifest `minSdkVersion`, declared permissions, JNI ABI directories, native-library footprint, and AAR size; it fails closed if the manifest cannot be parsed, the minimum SDK exceeds API 29, either required ABI is missing, or the AAR exceeds the 300 MiB ceiling. The workflow uploads the POM, AAR, checksum output, and JSON report for review. This is artifact-only evidence, not proof of final APK size or renderer/security parity.

## Required next implementation checkpoint

1. Complete the isolated ARM64/x86_64 APK-size probe after the AGP 9.1.1 toolchain migration passes CI; record the actual packaged size delta before considering dependency inclusion.
2. Build a GeckoView adapter behind the existing `BrowserEngine` contract without changing the production renderer selection.
3. Map top-level and subframe navigation separately; preserve exact-host allowlisting and reject unsupported schemes by default.
4. Map loading, history, TLS/security errors, file prompts, and lifecycle. Close all sessions before clearing GeckoView storage.
5. Define a Safe Browsing/content-blocking policy equivalent or explicitly document the gap and block release until an acceptable control exists.
6. Run API 29/API 36 emulator smoke tests on both ABI flavors and compare APK size against the WebView baseline.
7. Switch the production renderer only after parity tests and the security gate pass.

- [Android Gradle Plugin 9.1.0/9.1.1 release notes](https://developer.android.com/build/releases/agp-9-1-0-release-notes)
- [Migrate to AGP built-in Kotlin](https://developer.android.com/build/migrate-to-built-in-kotlin)
- [GeckoView ContentBlocking.Settings](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html)
- [GeckoView SafeBrowsingProvider](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.SafeBrowsingProvider.html)

## Stable candidate and references

Candidate coordinate (not yet added to Gradle):

```kotlin
implementation("org.mozilla.geckoview:geckoview:161.0.20261130185826")
```

- [Mozilla GeckoView quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)
- [Mozilla GeckoView architecture](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/contributor/geckoview-architecture.html)
- [GeckoSession NavigationDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.NavigationDelegate.html)
- [GeckoSession ProgressDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.ProgressDelegate.html)
- [GeckoSession PromptDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.PromptDelegate.html)
- [GeckoView StorageController](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/StorageController.html)
- [Mozilla Maven artifact listing](https://maven.mozilla.org/maven2/org/mozilla/geckoview/)
- [Maven artifact metadata and reported AAR size](https://mvnrepository.com/artifact/org.mozilla.geckoview/geckoview/161.0.20261130185826)

## Acceptance rule

Do not remove WebView or make GeckoView the default until every required next-checkpoint item has evidence attached to the pull request. A green compile alone is not renderer parity.
