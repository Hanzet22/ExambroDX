# GeckoView adapter implementation

## Scope

This change adds the first GeckoView implementation of the renderer-independent `BrowserEngine` contract. It is a development integration, not a production renderer switch.

- GeckoView: `org.mozilla.geckoview:geckoview:161.0.20261130185826`.
- Shipping ABI: `arm64-v8a` only, through the existing `device` flavor.
- CI ABI: `x86_64` only, through the existing `ci` flavor.
- No 32-bit ABI is a target or build flavor.
- `device` ARM64 builds keep WebView selected.
- `ci` x86_64 builds select GeckoView so emulator CI exercises the adapter instead of only compiling it.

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
- Kotlin stdlib 2.2.0 is forced only on compile classpaths to align with the AGP 9.1 built-in Kotlin compiler; the GeckoView-declared runtime dependency graph remains intact.

## Renderer selection boundary

The renderer selection is source-set-specific:
- `src/device`: shipping ARM64 factory always selects Android System WebView; no GeckoView dependency is packaged.
- `src/ci`: x86_64 factory selects GeckoView, and the adapter/dependency exist only in this flavor so emulator CI exercises the real Activity UI and crash-recovery flow.

The CI flavor is not a shipping target. Production selection must remain on WebView until physical ARM64 API 29/API 36 parity checks cover navigation policy, TLS handling, Safe Browsing, file uploads, storage clearing, accessibility, and crash recovery.

## ABI policy

The app's existing flavor filters are authoritative:
- `device` packages `arm64-v8a` and does not include GeckoView.
- `ci` packages `x86_64` for emulator CI only and includes GeckoView's x86_64 native payload.

The GeckoView AAR may contain additional native ABIs, but only the x86_64 payload is packaged by the CI flavor. Do not add `armeabi-v7a` or other 32-bit build variants.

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
