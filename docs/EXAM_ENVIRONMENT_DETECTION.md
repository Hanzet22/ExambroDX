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
| Lock-task mode | 31 | Reads ActivityManager.lockTaskModeState: 0 standard, 1 managed lock task, 2 user screen pinning | Does not provision or activate kiosk mode; managed lock task requires DPC/device-owner setup |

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

## Signal taxonomy reviewed against Android APIs and exam-integrity literature

### Supported Android signals

| Signal | What it establishes | What it does not establish | Decision |
|---|---|---|---|
| Android 15 screen-recording visibility callback | An activity owned by this app UID is visible to a system screen-recording session | Recorder identity, who initiated it, captured content, or whether another device is recording the display | Keep as a neutral, user-visible OS signal |
| `FLAG_SECURE` | Requests Android to exclude this app window from ordinary screenshots and non-secure displays | Protection against physical cameras, compromised OS paths, or every OEM capture path | Keep enabled only during an active exam session |
| `ActivityManager.lockTaskModeState` | Whether the device is in standard mode, user screen pinning, or managed Lock Task Mode | Whether a student is cheating or whether unmanaged device navigation is fully blocked | Keep as read-only device-mode information |
| Activity/window focus and lifecycle changes | The app lost or regained foreground focus | Which app opened, why focus changed, whether the user searched for answers, or whether the event was intentional | Do not record as misconduct evidence; no automatic action |
| Obscured-touch flags / touch filtering | A native touch event was obscured by another window, in full or partial form depending on the check used | Overlay identity, intent, or whether the overlay is malicious | Consider only as a narrow input-safety control for security-sensitive native buttons |

### Overlay and tapjacking protections

Android documents two relevant defenses:

- `HIDE_OVERLAY_WINDOWS` (Android 12 / API 31+) allows an app to opt out of third-party application overlays while its window is foregrounded. This is prevention, not a detector. It can interfere with legitimate floating tools, so it must not silently become a default exam restriction.
- `View.setFilterTouchesWhenObscured(true)` blocks fully obscured touches. Partial occlusion requires checking `MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED` explicitly. Android warns that this can interfere with benign apps and user experience.

These controls are not enabled globally in the current baseline. Before introducing them, test TalkBack, magnification, alternative input, floating keyboards, and other legitimate accessibility workflows. Prefer targeted protection of native confirmation controls over blanket overlay suppression. Never enumerate installed overlay apps to identify a supposed offender.

### Signals excluded by design

- **App inventory / process inventory:** ExambroDX does not enumerate installed or running apps.
- **Accessibility-service inventory:** ExambroDX does not inspect, disable, or classify assistive services.
- **Root / emulator / developer-option heuristics:** no heuristic is treated as a trustworthy integrity verdict; device customization and developer workflows can cause false positives, while determined modification can evade checks.
- **Camera, microphone, face, gaze, or user-presence monitoring:** not part of this product.
- **Focus-loss scoring or behavioral profiling:** app switching has many benign causes, including calls, notifications, system dialogs, assistive tools, and ordinary interruptions.
- **Remote attestation that requires server verification:** incompatible with the standalone, no-backend product boundary.

### Interpretation and response policy

Environment signals are diagnostic context, not an exam result. A signal must never by itself:

- terminate an exam session or submit answers;
- alter a score or mark a student as cheating;
- identify or accuse another application or person;
- silently disable accessibility or system features.

The user should see a neutral explanation and retain a documented recovery path. No telemetry or remote event upload is permitted. Any future local event log must be disclosed, minimized, and cleared with the exam session.

### Evidence notes

The existing literature review in the ExambroDX security workspace found that page-focus changes can be useful as a limited browser paradata signal in some web studies, but are nonspecific and have not been independently validated as proof of misconduct on an offline Android browser [Die16, Gra23]. BYOD exam controls remain bypassable in documented scenarios [Daw16, Bur22]. Reviews also describe privacy, fairness, anxiety, and user-experience costs from remote proctoring [Mar24, Con22]. The evidence supports transparent exam rules and proportionate, privacy-minimizing controls rather than escalating device surveillance [Muk23, New23].

This literature summary is based on the workspace's search summary, abstracts, and metadata; it is not a claim that every cited full text was independently reviewed in this development pass.

### Platform references

- [Android 15 screen recording detection](https://developer.android.com/about/versions/15/features)
- [Android secure sensitive activities: FLAG_SECURE and HIDE_OVERLAY_WINDOWS](https://developer.android.com/security/fraud-prevention/activities)
- [Android tapjacking risks and mitigations](https://developer.android.com/privacy-and-security/risks/tapjacking)
- [WindowManager API reference](https://developer.android.com/reference/android/view/WindowManager)
- [ActivityManager API reference](https://developer.android.com/reference/android/app/ActivityManager)
- [ExambroDX privacy-preserving exam environment literature review](https://app.undermind.ai/projects/a92080e4-67c7-4d8a-9175-cb666cb1959c?path=%2FPrivacy-preserving%20exam%20environment%20detection)

### AOSP implementation note: recording visibility versus secure pixels

Android's public API defines recording visibility in terms of activities owned by the registering process UID being included in a system screen-recording session. The Android Open Source Project's Android 16 `ScreenRecordingCallbackController` implementation determines this UID-level visibility by finding visible `ActivityRecord` instances in the recorded window container; that visibility calculation is separate from the secure-surface flag used to protect captured pixels. Therefore, an OS callback indicating that the app is visible in a recording must not be interpreted as proof that protected pixels were successfully captured. This is evidence about the AOSP implementation, not a guarantee that every OEM build behaves identically.

AOSP source: [ScreenRecordingCallbackController.java (Android 16 release)](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/android16-release/services/core/java/com/android/server/wm/ScreenRecordingCallbackController.java)
