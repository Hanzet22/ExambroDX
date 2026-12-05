# GeckoView Integration

**Status:** GeckoView is the active renderer on this development branch; release validation is still incomplete.  
**Target:** Android API 29+; distribution ABI: `arm64-v8a`.

## Dependency decision

- Channel: Mozilla Stable.
- Pinned artifact: `org.mozilla.geckoview:geckoview-arm64-v8a:161.0.20261130185826`.
- Repository: `https://maven.mozilla.org/maven2/`.
- The ABI-specific artifact is selected because this project currently targets `arm64-v8a`; do not remove the ABI filter without reviewing GeckoView packaging and APK size.
- The selected stable artifact declares a minimum compile SDK of API 37. This is a build-time requirement and does not change the app's runtime minimum.
- GeckoView's public documentation lists Android 8.0 / API 26 as its minimum system requirement, so API 29 is above the documented engine floor. The app's complete dependency graph and runtime still require CI/device validation.

## Android build toolchain

| Component | Pinned version |
|---|---:|
| Android Gradle Plugin | 9.1.1 |
| Gradle | 9.3.1 |
| compileSdk | 37 |
| targetSdk | 36 |
| minSdk | 29 |
| JDK | 17 |
| AGP built-in Kotlin | 2.4.0 (explicitly pinned) |
| Build Tools | 36.0.0 |

AGP 9.1.1 supports Android API 37 and requires Gradle 9.3.1 and JDK 17. The project uses AGP 9.1.1 built-in Kotlin support and the Kotlin compilerOptions DSL. The top-level buildscript pins KGP 2.4.0 because the resolved AndroidX 1.19.x Kotlin artifacts publish 2.4.0 metadata; Android's AGP migration guide supports KGP 2.2.10 or higher with built-in Kotlin.

The app's runtime compatibility remains API 29+. `compileSdk` and `targetSdk` are intentionally separate: compiling against API 37 does not opt the app into API 37 runtime behavior.

## Runtime and session ownership

- One `GeckoRuntime` is created per application process and held independently of Activity instances.
- Each browser host owns its `GeckoSession` and `GeckoView`.
- The host closes its session when its owning browser lifecycle ends. Runtime shutdown is not tied to Activity destruction.
- Do not create a new runtime for each Activity; Mozilla documents that only one active runtime may exist in a process.
- A production migration must preserve or deliberately restore session state across configuration changes and process recreation.

## Navigation policy

- Every app-initiated URL is validated before loading.
- GeckoView's `NavigationDelegate.onLoadRequest` validates top-level navigations and `onSubframeLoadRequest` validates iframe navigations, including redirects, using the same exact-host HTTPS policy.
- Do not loosen the host policy to substring matching.
- Do not allow HTTP, JavaScript, file, content, or arbitrary custom schemes as top-level or iframe navigation.
- This policy covers document/frame navigations, not every image, script, stylesheet, fetch, or other subresource request; it is not a complete network firewall.

## Active renderer integration and remaining validation

MainActivity now creates and hosts `GeckoViewHost`; Android System WebView is no longer the active Activity renderer on this branch. The migration is functionally wired but is not yet a release-complete engine replacement.

Implemented in the current branch:
1. User-mediated file selection through Android's document picker; only selected `content://` URIs are returned to GeckoView.
2. Camera, microphone, Android runtime permissions, and site content permissions are denied by default.
3. External responses and downloads are blocked until an explicit reviewed download flow exists.
4. User-confirmed clearing of Gecko profile site data and site settings.
5. HTTPS exact-host validation for app-initiated, top-level, and iframe navigations, including redirects.
6. Native Back/Forward/Reload/Stop controls, page progress, location updates, and navigation capability updates.
7. Session activation/deactivation with Activity foreground/background and Browser/Logs tab visibility.
8. Gecko session state is retained in memory across Activity configuration changes and restored into the replacement session. It is not written to a Bundle, preferences, files, or other persistent storage because GeckoSession state can contain form data.

Outstanding before release:
1. Process-death restoration is intentionally not persisted yet. A fresh process starts a clean browser session; adding durable restoration requires a separate privacy review because GeckoSession state can include form data.
2. Surface GeckoView load and TLS/certificate failures as distinct, user-readable native states and verify fail-closed behavior.
3. Validate document-picker grants, accepted MIME types, multi-select behavior, and upload flows on physical API 29–36 devices.
4. Exercise website-data clearing under success, failure, Activity recreation, and asynchronous completion; confirm calls obey the GeckoView `StorageController` threading contract.
5. Run an Android API compatibility matrix and physical-device tests. CI compilation alone does not establish runtime compatibility.
6. No System WebView fallback is configured. Do not add an automatic engine switch during an active exam; any future fallback must be an explicit startup decision with a clear warning that site data and session state are not shared.

Never claim production readiness, full GeckoView parity, or successful physical-device validation until these items have evidence.

## Update and size policy

GeckoView is bundled with the app. Engine security fixes therefore require dependency updates and a new application build/distribution. Review Mozilla release notes and security advisories regularly, pin exact versions, and record the update date.

Measure the actual APK/AAB size and install footprint in CI before release. Do not infer the installed size from Maven artifact download size. Keep the selected ABI-specific artifact unless a deliberate multi-ABI distribution decision is made.

## References

- [Mozilla GeckoView consumer quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)
- [GeckoView architecture](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/contributor/geckoview-architecture.html)
- [GeckoView API reference](https://mozilla.github.io/geckoview/javadoc/mozilla-central/)
- [Mozilla GeckoView Maven repository](https://maven.mozilla.org/?prefix=maven2/org/mozilla/geckoview/)
- [Android AGP 9.1 release notes](https://developer.android.com/build/releases/agp-9-1-0-release-notes)
- [Android built-in Kotlin migration](https://developer.android.com/build/migrate-to-built-in-kotlin)
