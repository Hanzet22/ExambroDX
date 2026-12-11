# ExambroDX Permission Audit

Scope: `app/src/main/AndroidManifest.xml` at commit `a99eeb4` (main), plus
platform integration points used by the browser, scanner, and session
activities. This audit feeds the Safety Deployment checklist and the
`ANTIGRAVITY CHEATS` red-team branch.

## Hard product rule

**ExambroDX never requests device-admin, device-owner, profile-owner, or any
managed-provisioning permission.** Locking a device down is a deployment
decision made by the school on the devices they control; the app itself stays
a normal, user-controlled APK. This is a deliberate divergence from the wider
Exambro ecosystem, where `amankenting/ExamBro`-style tools instruct schools to
run `dpm set-device-owner` so the app can force lock-task mode.

## Current manifest inventory

| Permission / feature | Purpose | Risk notes |
| --- | --- | --- |
| `android.permission.CAMERA` | Offline CameraX QR scanner (`QrScannerActivity`) | Runtime permission, requested only from the scanner flow |
| `android.permission.INTERNET` | WebView/GeckoView exam delivery | Normal permission |
| `usesCleartextTraffic="false"` | Rejects all plaintext HTTP | Enforced platform-side; matches `ExamUrlPolicy` |
| `uses-feature camera.any required=false` | Scanner is optional on camera-less devices | No install-time gate |

That is the complete list. There are no dangerous permissions beyond `CAMERA`,
no background services, no `RECEIVE_BOOT_COMPLETED`, no accessibility-service
abuse, and no `QUERY_ALL_PACKAGES`.

## Anti-cheat features that need **no** new permissions

These map the ecosystem research (see `ANTI_CHEAT_RESEARCH.md`) onto APIs the
app can use without admin rights:

| Ecosystem feature | ExambroDX approach | API surface |
| --- | --- | --- |
| Screenshot blocking | Optional per-session flag | `Window.setFlags(FLAG_SECURE)` — user-initiated |
| Floating-window / tapjacking cover | Already integrated | `ObscuredTouchPolicy` (`filterTouchesWhenObscured`) |
| Overlay app detection (Android 12+) | Already integrated | `Window.setHideOverlayWindows(true)` |
| Split-screen / multi-window escape | Session activity launch flags + policy | `android:resizeableActivity="false"` on the session activity if added |
| Screen pinning | Already integrated, user-initiated | `startLockTask()` without device owner (system shows the standard exit UX) |
| Notification distraction | Guidance only | Do **not** add `ACCESS_NOTIFICATION_POLICY`; DND state is only *read* in Requirements checks |
| Headset/earphone detection | Optional local check | `AudioManager` state read — read-only, no permission on API 29+ |

## Safety Deployment checklist

For schools that want a harder lockdown, deploy via existing device
management instead of app-held privileges:

1. Install the signed APK through the managed Play Store / MDM; do **not**
   grant device owner to the app.
2. Use MDM kiosk policy (lock-task allowlist containing `org.exambrodx`)
   if exam sessions must run unattended.
3. Keep `FLAG_SECURE` sessions enabled so recents screenshots are unavailable;
   on API 33+ the system also honors `setRecentsScreenshotEnabled(false)`.
4. Verify the exact-host allowlist before the session: the app rejects any
   HTTPS host that is not an exact, pre-approved hostname.
5. Confirm the build has no debuggable flag and that `allowBackup="false"`
   remains set.

## Launch path (verified)

The home-screen launcher is `org.exambrodx.crashrecovery.CrashRecoveryEntryActivity`,
declared with a `MAIN`/`LAUNCHER` intent-filter by the `:crash-recovery`
module manifest (a main implementation dependency, so every flavor has it).
It checks crash history before forwarding to `MainActivity` or showing the
recovery dialog. `MainActivity` therefore stays `exported="false"` with no
intent-filter; adding a second launcher on `MainActivity` would bypass the
recovery check and is explicitly forbidden.

- No manifest drift found beyond the two new non-exported activities
  (`ExamDirectoryActivity`, `EdxAuthoringActivity`). The permission surface is
  already minimal and compatible with the "no admin access" rule.
