# EDX Zero-State Reset (ZSR)

EDX Zero-State Reset (ZSR) is the system that returns ExambroDX to the exact state of a freshly downloaded install. It is deliberately **not** a cache cleanup: where *Clear website data* only removes browser storage, ZSR removes every byte the application owns on the device, which is the same end state as uninstalling and reinstalling the application from a fresh download.

## What ZSR does

ZSR uses the user-level Android API `ActivityManager.clearApplicationUserData()` (API 19+, available on every supported Android release). When invoked, Android removes:

- All app private files, databases, caches, and `SharedPreferences` (including the exam shortcuts and host preferences).
- All WebView storage: cookies, cache, Web Storage, form data, and SSL preferences.
- All diagnostic logs and stored crash-trace payloads held inside app storage.
- All external files the app placed in its own app-scoped external directories.

The system then force-stops the application process. No callback is guaranteed after the wipe; the next launch goes through `CrashRecoveryEntryActivity` into a `MainActivity` that behaves exactly like a first run after download.

## Platform behavior audit

`clearApplicationUserData()` is the same operation behind the system **Clear storage** button. Auditing the Android platform sources and platform documentation (AOSP `ActivityManagerService.clearApplicationUserData` → `PackageManagerService.clear` → `installd clearAppData`, and the platform javadoc), it clears: all internal app data (databases, `shared_prefs`, `files`, `cache`, `code_cache`, `no_backup`), the app's private area on external storage, all runtime permissions (reset to install state), the app's keystore namespace, all persisted URI grants, the notification state, all JobScheduler jobs, and the native library link. The preceding force stop also cancels package alarms and lets launchers clean dynamic shortcuts.

Three things are **not** covered by the system call, which the pre-wipe sequence and manifest handle:

1. **OBB expansion files** — the javadoc explicitly states they are not removed. ZSR deletes every app-owned `getObbDirs()` root manually before the wipe.
2. **App-specific external directories on some OEM builds and removable media** — documented cases exist where they survive the system wipe. ZSR deletes every `getExternalFilesDirs()` and `getExternalCacheDirs()` root manually before the wipe.
3. **The shared clipboard** — the system wipe does not touch it, so anything a student copied out of the exam would survive. ZSR clears it explicitly (`clearPrimaryClip()` on API 33+, an empty clip on earlier releases).
4. **Cloud restore after reinstall** — Auto Backup could resurrect data on the next install. ExambroDX disables it with `android:allowBackup="false"` in the manifest, so no cloud or device-to-device restore of app data can ever occur.

There are no other survivors by design:

- **Launcher shortcuts** — ExambroDX never pins launcher shortcuts (no `requestPinShortcut` anywhere); exam "shortcuts" are in-app history stored in preferences, which the wipe destroys.
- **Public storage** — the application never writes to shared storage on its own. The only externally stored artifacts are `.edx` packages the user explicitly saved through the system file dialog, which are user-owned documents by definition.
- **Downloads, MediaStore, accounts** — the application has no download handler, never inserts into MediaStore, and creates no accounts, so there is nothing to leave behind.

Persisted SAF URI grants are revoked by the system during the wipe; ZSR also releases them beforehand so access cannot linger if the system wipe is refused.

## What ZSR is not

- It is **not** "Clear website data". That action clears browser data only and retains the allowlist, shortcuts, and app preferences (see `FILE_PICKER_AND_LOCAL_DATA.md`).
- It is **not** a device-administrator or device-owner operation. ZSR uses a regular user-level API only, consistent with the project rule that stronger Lock Task Mode requires a device provisioned by an authorized device owner / DPC (`ARCHITECTURE.md`), never self-granted admin rights.

## Uninstall entry point

The ZSR settings surface also offers an optional hand-off to the system uninstaller via `Intent.ACTION_DELETE` with the app's `package:` URI. This opens the platform uninstall dialog, which always asks for its own explicit confirmation on its own surface. ExambroDX never removes itself silently.

## Confirmation flow

Two confirmations gate the wipe:

1. The ZSR settings card explains the consequences. The positive action starts the zero-state wipe; a neutral action opens the system uninstaller instead.
2. A second dialog restates that the wipe matches a fresh download, that the application closes immediately, and that it cannot be undone.

If the system refuses the wipe, the user sees a failure message and can retry or uninstall manually.

## Exit gate during an exam

The primary ZSR path during an examination is the **Finish** button in the top-right corner of the exam session screen:

1. The student presses **Finish**. A dialog demands the token provided by the proctor.
2. The application verifies the token offline with `ZsrExitGate` (HMAC-SHA256).
3. On success the pre-wipe sequence runs and the wipe starts. On failure the session stays locked and a rejection message is shown.

### Token mechanism

- The `.edx` package may carry a `zsrSecret` (16–128 characters of `[A-Za-z0-9+/=_-]`). Packages without a secret fall back to the documented default secret, which is intended for trials only; real deployments must set a per-exam secret.
- The expected token is the first 10 uppercase hex characters of `HMAC-SHA256(secret, "exambrodx-zsr-exit")`.
- The Proctor Version will generate these tokens from the same secret so the proctor never has to compute them by hand.
- Comparison is constant-time (`MessageDigest.isEqual`) and case-insensitive with surrounding whitespace trimmed.

### Pre-wipe sequence

Before `clearApplicationUserData()` is invoked, the application:

1. Releases all persisted SAF URI grants.
2. Deletes every app-owned external root: `getExternalFilesDirs()`, `getExternalCacheDirs()`, and `getObbDirs()`.
3. Leaves screen pinning (`stopLockTask()`).
4. Cancels all app notifications.
5. Removes all dynamic shortcuts.
6. Clears the shared clipboard.

Everything else (runtime permissions, WebView data, files, databases, preferences, logs, keystore) is revoked or destroyed by `clearApplicationUserData()` itself.

## Built into the student application, local by design

ZSR is a built-in system of the student application and runs entirely on the student device. The proctor has no remote control over it: there is no server, no push command, and no administrative channel that can trigger the reset. The proctor's only involvement is handing the student a short verification token, which the student must type after pressing Finish; the application itself performs every step of the wipe locally.

In the planned **Proctor Version**, the same built-in system will additionally be gated behind the proctor exit code and will gain a pre-wipe diagnostic export step (crash traces and diagnostic logs shared out before destruction). The execution still stays local to the student device.

## Implementation

- `app/src/main/java/org/exambrodx/platform/ZeroStateReset.kt` — the two operations (`wipeAllData`, `requestSystemUninstall`), the pre-wipe sequence, and their results.
- `app/src/main/java/org/exambrodx/platform/ZsrExitGate.kt` — offline HMAC-SHA256 token verification for the exit gate.
- `app/src/main/java/org/exambrodx/ExamSessionActivity.kt` — the Finish button handler and proctor-token dialog.
- `app/src/main/java/org/exambrodx/ExamSessionScreen.kt` — the top-right Finish button.
- `app/src/main/java/org/exambrodx/security/EdxExamDocument.kt` — the optional `zsrSecret` field on the `.edx` exam document.
- `app/src/main/java/org/exambrodx/MainActivity.kt` — the Settings confirmation dialogs and status reporting.
- `app/src/main/java/org/exambrodx/ExambroBrowserScreen.kt` — the ZSR settings card.

## Testing notes

- The wipe path cannot be exercised in a normal unit test because the process is killed by the system; verify on an emulator or device that after the wipe, relaunch shows first-run state (empty shortcuts, cleared preferences, no diagnostic logs).
- Verify that the system uninstaller dialog appears and can be cancelled without side effects.
- Verify the localization of all ZSR strings across the four supported locales (`AppLanguageTest`).
