# Exam Environment Detection and Protection

**Status:** Initial implementation
**Platform:** Android 12+ (API 31), target SDK 36, ARM64

## Purpose

ExambroDX reports a small set of Android-owned environment signals that help the user understand which protections are active during an exam. These signals are not a cheating verdict, device-integrity attestation, or remote-proctoring system.

## Implemented signals

| Signal | Minimum API | Behavior | Limit |
|---|---:|---|---|
| Secure window | 31 | Applies FLAG_SECURE only while an exam session is active | Blocks ordinary screenshots and non-secure display capture, but cannot stop an external camera or guarantee every vendor capture path is blocked |
| Screen-recording visibility | 35 | Uses DETECT_SCREEN_RECORDING and WindowManager.addScreenRecordingCallback while an exam session is active | Reports whether ExambroDX is visible in a system screen recording; does not identify the recorder, cover every capture path, or prove that recording is absent |
| Lock-task mode | 31 | Reads ActivityManager.lockTaskModeState and distinguishes standard mode, user screen pinning, and managed lock-task mode | Does not provision or activate kiosk mode; managed lock task requires DPC/device-owner setup |

## Why the Android 14 screenshot callback is not used

Android 14 provides a privacy-preserving screenshot callback for a specific hardware-button screenshot gesture. Android documents that the callback is not invoked while the activity has FLAG_SECURE set. ExambroDX therefore protects the exam window during an active session instead of claiming simultaneous screenshot-attempt detection for that protected window.

## Not implemented by design

- Installed-application inventory or broad package scanning.
- Accessibility-service inventory or disabling assistive services.
- Root/emulator heuristics as a pass/fail condition.
- Camera, microphone, face, gaze, or biometric monitoring.
- Keystroke profiling, answer inspection, or page-content collection.
- Uploading events to a server, cloud, account, or telemetry endpoint.
- Automatic exam termination, score penalties, or accusations based on a single environment signal.

## User-facing behavior

The environment panel is visible to the user and updates using Android-provided state. During an active session, secure-window protection is enabled. If Android 15 reports that ExambroDX is visible in a screen recording, the app displays a neutral status message. Ending the session clears the secure-window flag only after local website-data cleanup.

## Physical-device validation still required

Test on physical ARM64 devices across Android 12, 13, 14, and 15+ where available. Confirm screenshot behavior, screen-casting behavior, Android 15 recording callback behavior with secure-window protection enabled, lock-task labels, TalkBack access, and restoration of normal display behavior after a session. Record device model and OS/API level only; do not record exam answers, credentials, page text, or user identity.
