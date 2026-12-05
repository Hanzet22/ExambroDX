# ExambroDX Android application

The native Android Gradle project is rooted at this repository.

## Current baseline

- Kotlin native Activity and browser lifecycle.
- Java `WebViewSettingsAdapter` centralizes hardened Android WebView settings.
- Android System WebView as the external exam-page renderer.
- minSdk 29 (Android 10), compile/target SDK 36.
- API 29 uses a bounded uncaught Java/Kotlin crash-marker fallback; API 30+ uses Android process-exit history.
- HTTPS-only navigation on the default port.
- Exact-host allowlist, editable locally through the Allowed hosts dialog.
- Safe Browsing enabled, TLS errors cancelled, mixed content disabled.
- Local file/content access disabled; no JavaScript-to-native bridge.
- Native URL bar, Open, Back, Forward, Reload, loading/status indicators.

## Build

Use JDK 17 and Gradle 8.13 or a compatible Gradle 8.x distribution:

```sh
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The resulting debug APK is under `app/build/outputs/apk/debug/`.

## Important limitations

This is an early implementation baseline, not a finished exam browser. GeckoView is the planned replacement renderer; the current checked-in Activity still uses Android System WebView until the migration passes feature-parity and runtime tests. Additional exact hostnames must be entered by the user or organizer; wildcard hosts are intentionally unsupported. Only top-level navigation is checked by this policy. Subresource requests are still handled by WebView and the remote site.

Managed Lock Task Mode requires authorized device-owner/DPC provisioning. Screen pinning and fullscreen are not equivalent to managed kiosk security.

Rust, C++, and Go modules are not yet linked to the Android app. Their integration remains gated by a concrete need and a tested narrow interface.
