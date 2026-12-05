# GeckoView adapter implementation

## Scope

This change adds the first GeckoView implementation of the renderer-independent `BrowserEngine` contract. It is a development integration, not a production renderer switch.

- GeckoView: `org.mozilla.geckoview:geckoview:161.0.20261130185826`.
- Shipping ABI: `arm64-v8a` only, through the existing `device` flavor.
- CI ABI: `x86_64` only, through the existing `ci` flavor.
- No 32-bit ABI is a target or build flavor.
- WebView remains the selected production renderer in `BrowserEngineFactory`.

## Implemented in this checkpoint

- Process-wide GeckoRuntime provider, created once using the application context.
- GeckoView + GeckoSession lifecycle and view attachment.
- Main-frame and subframe navigation callbacks routed through the existing host policy.
- Popup/new-window requests denied for the single-session exam-browser model.
- Back/forward capability updates, reload, stop, progress and page lifecycle callbacks.
- TLS-category load errors reported through the existing BrowserEngine client callback.
- Native GeckoView Safe Browsing configured for the default unsafe-site categories with the Google Safe Browsing provider; blocked Safe Browsing events are surfaced to the host.
- File prompt requests routed to the existing document picker callback, restricted to content URIs.
- Android, content, and media site permissions explicitly denied by default; no camera, microphone, location, notifications, or persistent-storage grant is made without a future product policy and user-facing flow.
- Website-data clearing closes the active session before clearing GeckoView runtime storage, then reopens a clean session.
- Kotlin stdlib forced to 2.2.0 in the app dependency graph to align with the AGP 9.1 built-in Kotlin compiler.

## Intentionally not enabled yet

`BrowserEngineFactory.ENABLE_GECKOVIEW_RENDERER` remains `false`. This keeps WebView as the production renderer while the adapter receives the first compile and integration pass. The flag should only be enabled after manual API 29/API 36 checks of navigation policy, TLS handling, Safe Browsing, file uploads, storage clearing, accessibility, and crash recovery.

## ABI policy

The app's existing flavor filters are authoritative:
- `device` packages `arm64-v8a`.
- `ci` packages `x86_64` for emulator CI only.

The GeckoView AAR may contain additional native ABIs, but those are not packaged by either app flavor. Do not add `armeabi-v7a` or other 32-bit build variants.

## Known parity work after the first integration

- Verify exact redirect and subframe behavior on representative exam platforms.
- Exercise Safe Browsing against Mozilla's supported test cases and verify blocked-navigation UX.
- Verify file prompt single/multiple selection and cancellation on API 29 and API 36.
- Verify clear-data completion and session recreation on device.
- Review media, permission, fullscreen, and crash-recovery delegate behavior before switching production selection.

## References

- [GeckoView consumer quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)
- [GeckoSession NavigationDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.NavigationDelegate.html)
- [GeckoSession ProgressDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.ProgressDelegate.html)
- [ContentBlocking.Settings](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Settings.html)
- [ContentBlocking.Delegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/ContentBlocking.Delegate.html)
- [StorageController](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/StorageController.html)
