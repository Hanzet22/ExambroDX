# Device Validation Checklist

This checklist separates automated emulator coverage from physical ARM64 validation.

## Automated emulator coverage

The Android CI workflow runs `app/src/androidTest` on an API 35 x86_64 emulator and covers:

- MainActivity starts and exposes accessible browser, DNS, session, Stop, and focus-mode controls.
- Stop halts the current page load without changing the exam-session state.
- Focus mode can be entered and exited; system bars can be temporarily revealed by an edge swipe.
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
4. Verify an unlisted host, a hostname lookalike, malformed DNS labels (leading/trailing hyphens, empty labels, and overlong labels), HTTP, user-info URL, and non-default port are rejected.
5. Change Android Private DNS between Off, Automatic, and a configured provider where available. Confirm the app reports Android's read-only status and never changes the device DNS setting.
6. Toggle Wi-Fi/mobile connectivity and confirm DNS status refreshes without a crash.
7. Request an attachment from a test page; confirm the system document picker opens, cancellation returns cleanly, and only `content://` selections are accepted.
8. Verify camera, microphone, geolocation, popup, and download requests are denied.
9. Start a session after opening an exam host. Confirm address and allowlist editing are blocked while active.
10. End the session and confirm the page stops, cookies, HTTP authentication, cache, form data, SSL preferences, and Web Storage are cleared, the local allowlist remains, and a new session can start after reopening a host.
11. Recreate the Activity by rotating the device during a session. Confirm the validated exam host is restored, the address bar remains locked, FLAG_SECURE is re-applied, and the page reloads. Confirm this does not claim to preserve WebView history or form state. Also background/foreground the app and record any state loss or unexpected navigation.
12. With an active exam session, force-stop ExambroDX from Android Settings or use a disposable test device to simulate abrupt process termination. On the next cold launch, confirm the app detects the persisted recovery marker, keeps FLAG_SECURE enabled and the address bar locked, clears WebView cookies/site data, then unlocks only after cleanup and marker removal succeed. If marker removal fails, confirm the app remains locked and displays a recovery message. Do not run this test during a real exam.
13. Rotate the device while end-session website-data cleanup is pending. Confirm the recreated Activity keeps FLAG_SECURE enabled and the address bar locked until cookie/site-data cleanup completes; then confirm the secure-window flag is cleared and controls unlock.
13. Enter focus mode, verify Android system bars hide, swipe from an edge to reveal transient bars, and exit focus mode from the app. Confirm this does not claim Lock Task Mode or prevent system navigation.
14. Press Stop during a test page load; confirm loading stops, the status text updates, and the exam-session phase remains unchanged.
15. Exercise WebView failure handling using a controlled emulator image/test fixture if available. Verify an unavailable provider or renderer termination displays an accessible recovery message; do not disable the system WebView provider on a primary-use device.
16. Test TalkBack, large font scale, landscape layout, and touch targets.

## Evidence to record

Record device model, Android version, WebView provider/version, app commit SHA, whether native Rust loaded, test date, and pass/fail notes. Do not record exam credentials, answers, or page contents.

A green CI run is not evidence that these physical-device checks have passed.

## Exam environment signals

- Start a session and confirm FLAG_SECURE is active; end the session and confirm it is cleared only after website-data cleanup finishes.
- On Android 15+, verify that the OS screen-recording visibility status updates when supported. It reports only whether ExambroDX is visible in a system recording; it does not identify the recorder or prove that no recording exists.
- Confirm standard mode, user-controlled screen pinning, and managed Lock Task Mode are reported distinctly. Managed Lock Task Mode must only be expected on a device provisioned by an authorized DPC/device owner.
- Confirm the environment status remains understandable with TalkBack and enlarged text.
- Do not record exam credentials, answers, page contents, screen images, or user identity in validation notes.

Android 14 screenshot detection is not used together with FLAG_SECURE: Android documents that the screenshot callback is not invoked while FLAG_SECURE is set. ExambroDX chooses to protect the exam window during the session rather than claim that it detects every screenshot attempt.

## WebView provider/renderer failure handling

The app has a provider-availability check and a fallback view for provider setup failure or renderer termination. The standard CI emulator does not currently force provider absence or renderer crashes, so those failure paths are implementation coverage, not yet a passed automated acceptance test. Validate them only on a disposable test emulator image or dedicated test device.
