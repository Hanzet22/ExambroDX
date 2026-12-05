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
| Artifact footprint | Maven Repository reports the AAR at approximately 238.2 MB | Size risk; measure actual APK delta before adding |
| Runtime model | One process-lifetime `GeckoRuntime`, one or more explicit `GeckoSession` objects, and a `GeckoView` display | Architecture confirmed |
| Navigation | GeckoView exposes top-level and subframe navigation delegates and back/forward capability callbacks | API mapping available |
| Data clearing | `StorageController.clearData` requires sessions to be closed first | Lifecycle requirement |
| File selection | `PromptDelegate.onFilePrompt` can return a prompt response from Android-selected content URIs | API mapping available |
| Security errors | `WebRequestError` distinguishes security-category failures, including certificate and SSL errors | Must fail closed |
| Safe Browsing parity | No direct one-to-one mapping from the current WebView Safe Browsing callback was established in this checkpoint | Open security gate |
| ABI/minSdk | Exact Stable AAR manifest and packaged native ABI set have not yet been inspected in CI | Open build gate |

## Why the dependency is not added yet

The candidate AAR is reported at approximately 238.2 MB before APK packaging and ABI filtering. Adding it immediately would introduce a large binary and transitive dependency surface before the project has measured the actual ARM64 APK delta, checked the x86_64 CI package, and verified the AAR's manifest and native libraries. A dependency-only commit would therefore make the project heavier without proving the renderer can safely replace WebView.

This is a deliberate staging decision, not a cancellation of GeckoView migration. Keep the current WebView implementation operational while the preflight gate is closed.

## Automated artifact-only preflight

The follow-up branch adds `.github/workflows/geckoview-artifact-preflight.yml` and `scripts/ci/inspect-geckoview-aar.py`. The workflow downloads the pinned Stable POM/AAR without adding GeckoView to the application classpath. It records manifest `minSdkVersion`, declared permissions, JNI ABI directories, native-library footprint, and AAR size; it fails closed if the manifest cannot be parsed, the minimum SDK exceeds API 29, either required ABI is missing, or the AAR exceeds the 300 MiB ceiling. The workflow uploads the POM, AAR, checksum output, and JSON report for review. This is artifact-only evidence, not proof of final APK size or renderer/security parity.

## Required next implementation checkpoint

1. Use the preflight artifact to confirm the exact manifest, permission set, native ABI contents, and AAR footprint; then measure the actual APK delta in an isolated build before considering dependency inclusion.
2. Build a GeckoView adapter behind the existing `BrowserEngine` contract without changing the production renderer selection.
3. Map top-level and subframe navigation separately; preserve exact-host allowlisting and reject unsupported schemes by default.
4. Map loading, history, TLS/security errors, file prompts, and lifecycle. Close all sessions before clearing GeckoView storage.
5. Define a Safe Browsing/content-blocking policy equivalent or explicitly document the gap and block release until an acceptable control exists.
6. Run API 29/API 36 emulator smoke tests on both ABI flavors and compare APK size against the WebView baseline.
7. Switch the production renderer only after parity tests and the security gate pass.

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
