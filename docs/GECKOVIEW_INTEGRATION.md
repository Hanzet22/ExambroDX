# GeckoView Integration

**Status:** Initial engine foundation committed; Activity migration is not complete.  
**Target:** Android API 29+; distribution ABI: `arm64-v8a`.

## Dependency decision

- Channel: Mozilla Stable.
- Pinned artifact: `org.mozilla.geckoview:geckoview-arm64-v8a:161.0.20261130185826`.
- Repository: `https://maven.mozilla.org/maven2/`.
- The ABI-specific artifact is selected because this project currently targets `arm64-v8a`; do not remove the ABI filter without reviewing GeckoView packaging and APK size.
- The selected stable artifact was visible in Mozilla's Maven repository during the December 2026 dependency review. Do not silently move to Beta or Nightly.
- GeckoView's public documentation lists Android 8.0 / API 26 as its minimum system requirement, so API 29 is above the documented engine floor. The app's complete dependency graph and runtime still require CI/device validation.

## Runtime and session ownership

- One `GeckoRuntime` is created per application process and held independently of Activity instances.
- Each browser host owns its `GeckoSession` and `GeckoView`.
- The host closes its session when its owning browser lifecycle ends. Runtime shutdown is not tied to Activity destruction.
- Do not create a new runtime for each Activity; Mozilla documents that only one active runtime may exist in a process.
- A production migration must preserve or deliberately restore session state across configuration changes and process recreation.

## Navigation policy

- Every app-initiated URL is validated before loading.
- GeckoView's `NavigationDelegate.onLoadRequest` validates top-level navigations, including redirects, using the existing exact-host HTTPS policy.
- Do not loosen the host policy to substring matching.
- Do not allow HTTP, JavaScript, file, content, or arbitrary custom schemes as top-level exam navigation.
- Do not treat this top-level policy as a complete subresource firewall.

## Migration gate before GeckoView becomes the primary renderer

The current MainActivity still uses Android System WebView. The new GeckoView host is a compiled integration foundation, not yet the active browser. Do not remove WebView until the following parity work is implemented and tested:

1. User-mediated file chooser / document picker.
2. Web permission mediation with deny-by-default behavior.
3. Explicit download handling.
4. User-visible website-data clearing, including Gecko profile storage and cookies.
5. Back/forward state, page progress, errors, TLS/security state, and accessibility.
6. Activity lifecycle, configuration changes, process death, and session restoration.
7. Startup-only fallback selection with clear user feedback.

Never switch engines silently during an active exam. GeckoView and Android System WebView do not share cookies, site storage, or a guaranteed transferable page/session state.

## Update and size policy

GeckoView is bundled with the app. Engine security fixes therefore require dependency updates and a new application build/distribution. Review Mozilla release notes and security advisories regularly, pin exact versions, and record the update date.

Measure the actual APK/AAB size and install footprint in CI before release. Do not infer the installed size from Maven artifact download size. Keep the selected ABI-specific artifact unless a deliberate multi-ABI distribution decision is made.

## References

- [Mozilla GeckoView consumer quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)
- [GeckoView architecture](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/contributor/geckoview-architecture.html)
- [GeckoView API reference](https://mozilla.github.io/geckoview/javadoc/mozilla-central/)
- [Mozilla GeckoView Maven repository](https://maven.mozilla.org/?prefix=maven2/org/mozilla/geckoview/)
- [Mozilla GeckoView minimum system requirements and update notes](https://wiki.mozilla.org/Mobile/GeckoView)
