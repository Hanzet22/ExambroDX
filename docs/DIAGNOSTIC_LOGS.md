# ExambroDX diagnostic logs

The Logs tab displays locally stored ExambroDX events and crash reports. It is not a system-wide Logcat viewer.

## Repeated-crash recovery

Repeated-crash detection and its popup UI live in the standalone Android library module `:crash-recovery`, not in `MainActivity`.

- The library contributes `CrashRecoveryEntryActivity` as the app's launcher entry point.
- The entry Activity reads `ActivityManager.getHistoricalProcessExitReasons()` before launching `MainActivity`. This means a crash during MainActivity initialization cannot bypass the next-launch recovery check.
- The library filters records to the main application process and counts only the two newest unhandled exits after the feature baseline. Both must be Java/Kotlin or native crashes.
- ANRs, normal exits, exits from other processes, and history predating the feature baseline do not count.
- The first-use baseline prevents old exit history from a previous app version or earlier testing session from triggering a false recovery notice.
- A dedicated, non-exported `CrashRecoveryActivity` hosts the popup. It is a separate Activity component in the same installed app and APK.
- The newest crash timestamp is marked as notified only after the recovery dialog is displayed.
- The recovery module does not depend on the app's diagnostic-log implementation.

Android has already terminated a crashed process, so the app cannot display its own Activity dialog inside that dead process. This is an app-managed recovery popup on the next foreground launch, not Android's system-owned crash dialog.

## References

- [Android Developers: Crashes](https://developer.android.com/topic/performance/issues/crash)
- [Android Developers: ApplicationExitInfo](https://developer.android.com/reference/android/app/ApplicationExitInfo)
- [Android Developers: ActivityManager.getHistoricalProcessExitReasons](https://developer.android.com/reference/android/app/ActivityManager#getHistoricalProcessExitReasons(java.lang.String,int,int))
- [Android Developers: Analyze a stack trace](https://developer.android.com/studio/debug/stacktraces)
