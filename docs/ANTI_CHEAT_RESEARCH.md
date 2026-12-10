# Anti-Cheat Research: Exambro Ecosystem → ExambroDX

Field research into how real-world Exambro-class Indonesian exam browsers
implement anti-cheat, and how ExambroDX adapts the ideas **without device
admin or device-owner privileges**. This document backs the `ANTIGRAVITY
CHEATS` branch, which is a red-team harness for validating these behaviors.

## Sources (web research)

- **Google Play listing — Exambro / Exambro SEMUA UJIAN (Dewantara/Telyu):**
  advertised features include screenshot blocking, notification blocking,
  split-screen/multi-window blocking, floating-window and clipboard blocking,
  forced fullscreen, and an exam proctor code required to leave an exam.
  <https://play.google.com/store/apps/details?id=io.github.dewantara365.exambro>
- **amankenting/ExamBro (GitHub):** the well-known device-owner pattern —
  provisioning script runs `dpm set-device-owner`, then the app uses
  `startLockTask()` to pin the whole device for the exam. Requires ADB access
  to every student device. <https://github.com/amankenting/ExamBro>
- **Android developer documentation:** overlay protection APIs
  `Window.setHideOverlayWindows(boolean)` (API 31+) and
  `View.filterTouchesWhenObscured` (touch filtering), `FLAG_SECURE`
  (screenshots/recents thumbnails), `ActivityManager` lock-task exit rules,
  and `setRecentsScreenshotEnabled` (API 33+).
- **General Indonesian school IT write-ups** (e.g. `cara install Exambro
  device owner`) confirming that most hardened Exambro deployments depend on
  device-owner provisioning, which is exactly what ExambroDX will not use.

## Ecosystem feature → ExambroDX adaptation

| # | Ecosystem feature | Requires admin in ecosystem? | ExambroDX adaptation (user-controlled only) | Status |
| --- | --- | --- | --- | --- |
| 1 | Screenshot / recents blocking | No (`FLAG_SECURE`) | Session-scoped `FLAG_SECURE`, toggled from the exam screen | Partially available; wire the toggle |
| 2 | Split-screen / pop-up view blocking | Some use kiosk mode | Session activity is not resizable and navigation is policy-gated; back/out-of-app is surfaced as a status event | Covered by policy engine |
| 3 | Floating window / overlay apps | No | `ObscuredTouchPolicy` (touch filtering) + `setHideOverlayWindows` on API 31+ | **Implemented** (`platform/ObscuredTouchPolicy.kt`) |
| 4 | Notification blocking | Some use DND write access | Read-only DND/ricochet status in Device Requirements; never write settings | **Implemented (read-only)** |
| 5 | Screen pinning / kiosk | Yes (`lockTaskMode`) in ExamBro | `startLockTask()` without owner: system shows its own exit dialog, teacher PIN handled by the OS | **Implemented** (`platform/AppPinning.kt`) |
| 6 | Proctor exit code | No | Local exam-session exit gate (package password reuse) before finishing the session | Available in session flow |
| 7 | Headset/earphone detection | No | `AudioManager` device-state read shown in Requirements | Read-only |
| 8 | URL allowlist / exact host | No | `ExamUrlPolicy` + Rust `NativeExamUrlPolicy`: HTTPS-only, default port, exact host, no userinfo/IP/encoding tricks | **Implemented, real-time** |
| 9 | Clipboard / copy blocking | No | Session flag `FLAG_SECURE` plus policy rejects non-exam navigation | Follow-up |
| 10 | Encrypted exam files | N/A | `.edx` AES-256-GCM packages (`EdxPackageCodec`) | **Implemented** |

## Why no device owner

1. Device-owner provisioning is destructive (wipes the device) and is the
   single biggest adoption blocker reported by schools using ExamBro-style
   setups.
2. Holding admin rights would put ExambroDX in the Play policy "device admin
   abuse" risk class.
3. Everything the ecosystem achieves for the *exam session* (items 1, 3, 4, 5,
   8, 10) is reachable with ordinary user-level APIs; only whole-device kiosk
   lockdown genuinely needs an owner, and that belongs to the school's MDM,
   not to the app.

## ANTIGRAVITY CHEATS branch purpose

This branch is a red-team harness, not a release feature set:

- The **Exam Directory** screen lists the 11 candidate web addresses used to
  prove the real-time Rust URL policy: `furmony.com`, `furpolis.com`,
  `gran-turismo.com`, `oracle.com`, `smkn1mandau.vercel.app`, the Google Forms
  form, `google.com`, `search.brave.com`, `iwag.furries.id`, `furries.id`,
  `anthro.id`.
- Every candidate is validated per-navigation by `NativeExamUrlPolicy`
  (Rust via JNI, Kotlin fallback) before a browser load is allowed.
- Attempts to open blocked candidates (subdomains, non-HTTPS, encoded hosts)
  must fail closed with a visible status, which is exactly what CI and manual
  QA should exercise.
