# Device Validation Checklist

This checklist separates automated emulator coverage from physical ARM64 validation.

## Automated emulator coverage

The Android CI workflow runs `app/src/androidTest` on an API 35 x86_64 emulator and covers:

- MainActivity starts and exposes accessible browser, DNS, and session status controls.
- WebView local file/content access is disabled.
- Mixed content is blocked.
- Automatic JavaScript windows and multiple windows are disabled.
- JavaScript and DOM storage remain enabled for exam-site compatibility.
- URL policy accepts an exact allowlisted HTTPS host and rejects hostname lookalikes and cleartext URLs.

The emulator uses the Kotlin URL-policy fallback because the repository packages only `arm64-v8a` native code.

## Physical ARM64 device validation

Run these checks on an Android 12+ ARM64 device using the CI debug APK:

1. Install and launch ExambroDX; confirm no startup crash.
2. Confirm `RustUrlPolicy.isNativeAvailable()` is true using a temporary debug diagnostic or debugger. Do not infer native loading merely from a successful URL test.
3. Open an exact allowlisted HTTPS exam host; verify it loads.
4. Verify an unlisted host, a hostname lookalike, HTTP, user-info URL, and non-default port are rejected.
5. Change Android Private DNS between Off, Automatic, and a configured provider where available. Confirm the app reports Android's read-only status and never changes the device DNS setting.
6. Toggle Wi-Fi/mobile connectivity and confirm DNS status refreshes without a crash.
7. Request an attachment from a test page; confirm the system document picker opens, cancellation returns cleanly, and only `content://` selections are accepted.
8. Verify camera, microphone, geolocation, popup, and download requests are denied.
9. Start a session after opening an exam host. Confirm address and allowlist editing are blocked while active.
10. End the session and confirm the page stops, site data is cleared, the local allowlist remains, and a new session can start after reopening a host.
11. Rotate the device and background/foreground the app during a session; record any state loss or unexpected navigation.
12. Test TalkBack, large font scale, landscape layout, and touch targets.

## Evidence to record

Record device model, Android version, WebView provider/version, app commit SHA, whether native Rust loaded, test date, and pass/fail notes. Do not record exam credentials, answers, or page contents.

A green CI run is not evidence that these physical-device checks have passed.
