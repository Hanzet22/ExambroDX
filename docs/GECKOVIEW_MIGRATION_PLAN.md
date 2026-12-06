# GeckoView migration plan

**Status:** Renderer-independent contract, WebView adapter, and initial MainActivity integration are implemented on stacked draft branches. PR #21's combined API 29/API 36 CI is green. GeckoView preflight is recorded in [the preflight checkpoint](GECKOVIEW_PREFLIGHT_CHECKPOINT.md); GeckoView is not yet integrated.  
**Target platform:** Android 10+ (API 29), shipping ABI `arm64-v8a`, CI ABI `x86_64`.  
**Current renderer:** Android System WebView.

## Decision

Move the browser renderer to Mozilla GeckoView while keeping the application shell, navigation UI, settings, dialogs, URL policy, and recovery flow native.

Mozilla describes GeckoView as a self-contained engine intended for browser-oriented Android applications. Its current upstream minimum SDK is API 26; ExambroDX's API 29 floor therefore has three API levels of headroom. Verify the exact pinned AAR's manifest and ABI contents before adding it to the app.

Do not ship a Nightly dependency. Use a pinned Stable release, record the selected version and release date, and define a regular security-update cadence.

## Migration sequence

1. **Contract:** Add `org.exambrodx.browser.BrowserEngine` as the renderer-independent interface. This initial contract is now present on the working branch.
2. **WebView adapter:** Implemented as `WebViewBrowserEngine`. It owns WebView setup, clients, navigation decisions, history, file chooser mediation, website-data clearing, and renderer destruction.
3. **Activity decoupling:** Initial integration is implemented: `MainActivity` depends on `BrowserEngine` and its client callbacks; URL allowlist policy and native UI state remain in the Activity.
4. **GeckoView preflight and adapter:** Preflight is documented. Before adding the Stable AAR, inspect its manifest, ABI contents, permissions, and APK-size impact; then implement the contract with `GeckoRuntime`, `GeckoSession`, and `GeckoView`.
5. **Parity and release:** Run the security, accessibility, lifecycle, API 29/API 36, ABI, and APK-size gates below before considering WebView removal.

Do not treat steps 1–3 as a completed GeckoView migration. The production path now uses the WebView adapter through `BrowserEngine`, but GeckoView is not integrated. The next step is the artifact-inspection and isolated adapter checkpoint in [GECKOVIEW_PREFLIGHT_CHECKPOINT.md](GECKOVIEW_PREFLIGHT_CHECKPOINT.md).

## API model

GeckoView uses three principal objects:

- `GeckoRuntime`: one process-wide engine runtime for the application.
- `GeckoSession`: a browsing context, conceptually similar to a tab.
- `GeckoView`: the Android View that displays an attached session.

Keep the runtime owned by an application-level component, retain explicit session references, and define clear create/open, attach, pause/resume, detach, save/restore, and close behavior. Do not recreate the runtime for every Activity recreation.

## Current WebView responsibilities → GeckoView APIs

| Existing responsibility | GeckoView surface | Migration notes |
|---|---|---|
| URL and redirect policy | `GeckoSession.NavigationDelegate.onLoadRequest` | Called before top-level loads; inspect request URI, target, redirect flags, and user gesture. Return an explicit allow/deny result. |
| Subframe policy | `onSubframeLoadRequest` | Decide separately; do not silently assume top-level policy covers every iframe or subresource. |
| URL bar and history controls | `NavigationDelegate.onLocationChange`, `onCanGoBack`, `onCanGoForward` | Update native state only from committed navigation callbacks. |
| Loading indicator | `GeckoSession.ProgressDelegate.onPageStart`, `onProgressChange`, `onPageStop` | Map progress to the existing native progress/status UI. |
| Site security state | `ProgressDelegate.onSecurityChange` | Translate Gecko security information into clear native status; never downgrade TLS failures to success. |
| Page title and fullscreen | `GeckoSession.ContentDelegate` | Handle title and fullscreen transitions without surrendering native exit controls. |
| File uploads | `GeckoSession.PromptDelegate.onFilePrompt` | Use Android's system document picker; validate returned content URIs and persist only grants that are needed. |
| Site/device permissions | `GeckoSession.PermissionDelegate` | Deny by default; request Android runtime permission only after an explicit user-mediated flow. Persist content-permission decisions deliberately. |
| Downloads / external responses | `GeckoSession.ContentDelegate.onExternalResponse` | Require a user-visible download policy; validate scheme, host, MIME type, filename, and destination. |
| Engine crash | `GeckoSession.ContentDelegate.onCrash` and runtime/session recovery APIs | Integrate with existing diagnostics without confusing Gecko content-process crashes with the app's main-process crash policy. |

The API names above are taken from Mozilla's current JavaDoc. Confirm signatures and behavior against the exact pinned Stable version before implementation; current mozilla-central JavaDoc can describe newer APIs than the selected Stable release.

## Security requirements

1. Keep URL validation in a renderer-independent policy module. GeckoView delegates should call that policy rather than duplicating hostname parsing.
2. Reject unsupported schemes and handle external intents explicitly. Do not automatically forward arbitrary page-controlled URIs to Android.
3. Preserve HTTPS-first behavior, exact-host allowlisting, redirect checks, and a strict TLS-failure policy.
4. Review GeckoRuntime and GeckoSession settings individually. Android WebView flags do not have guaranteed one-to-one GeckoView equivalents.
5. Do not expose privileged JavaScript bridges to untrusted exam pages.
6. Deny camera, microphone, geolocation, notifications, and other permissions by default until a documented exam workflow requires them.
7. Treat uploads and downloads as untrusted input and keep user confirmation in the native shell.
8. Review crash reporting, telemetry defaults, data retention, and third-party notices before release.

## Build and release gates

- Pin a Stable GeckoView artifact and verify its published AAR manifest declares a minimum SDK no higher than 29.
- Verify the AAR contains the expected `arm64-v8a` and `x86_64` native libraries; keep the shipping APK ARM64-only and CI APK x86_64-only.
- Record the APK size increase and set a reviewed size budget before merging.
- Build both ABI flavors and run engine-startup smoke tests on API 29 and API 36.
- Test URL policy, redirects, back/forward, reload, page errors, TLS failures, downloads, uploads, permissions, and process recreation.
- Test TalkBack, keyboard/D-pad navigation, text scaling, zoom, orientation changes, and reduced-motion behavior.
- Test engine/content-process failure separately from main-process crash recovery.
- Update GeckoView promptly when Mozilla publishes security fixes; a bundled engine does not update itself through Android System WebView.

## Official references

- [Mozilla GeckoView overview](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/index.html)
- [GeckoView consumer quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)
- [GeckoView architecture: View, Runtime, and Session](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/contributor/geckoview-architecture.html)
- [GeckoSession.NavigationDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.NavigationDelegate.html)
- [GeckoSession.ProgressDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.ProgressDelegate.html)
- [GeckoSession.ContentDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.ContentDelegate.html)
- [GeckoSession.PromptDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.PromptDelegate.html)
- [GeckoSession.PermissionDelegate](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.PermissionDelegate.html)
- [Mozilla Bug 1982312: raise GeckoView minSdkVersion to 26](https://bugzilla.mozilla.org/show_bug.cgi?id=1982312)
- [Mozilla Maven repository](https://maven.mozilla.org/maven2/org/geckoview/)
