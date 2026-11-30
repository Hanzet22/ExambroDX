# ExambroDX Android application

The native Android Gradle project is rooted at this repository.

## Current baseline

- Kotlin native Activity and browser lifecycle.
- Android System WebView as the external exam-page renderer.
- minSdk 31 (Android 12), compile/target SDK 36.
- HTTPS-only initial URL policy; exact starting-host top-level navigation.
- Safe Browsing enabled, TLS errors cancelled, mixed content disabled.
- Local file/content access disabled; no JavaScript-to-native bridge.
- Native URL bar, Open, Back, Forward, Reload, and loading/status indicators.

## Build

Use JDK 17 and Gradle 8.13 or a compatible Gradle 8.x distribution:

```sh
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The resulting debug APK is under `app/build/outputs/apk/debug/`.

## Important limitations

This is an early implementation baseline, not a finished exam browser. The exact-host navigation policy may block legitimate authentication redirects or exam-site subdomains. A configurable, locally stored exact-host allowlist is the next browser-policy milestone.

Managed Lock Task Mode requires authorized device-owner/DPC provisioning. Screen pinning and fullscreen are not equivalent to managed kiosk security.

Rust, C++, and Go modules are not yet linked to the Android app. Their integration remains gated by a concrete need and a tested narrow interface.
