# ExambroDX diagnostic logs

The Logs tab displays locally stored ExambroDX events, uncaught Java/Kotlin exception stack traces, and Android historical process-exit records. It is not a system-wide Logcat viewer.

## Crash report collection

- `DiagnosticLogStore` is installed from `ExambroDXApplication.onCreate()`, before the launcher router Activity is created.
- On Android 11+ (API 30+), the store imports up to 32 historical process-exit records for the app's main process.
- On Android 10 (API 29), where `ApplicationExitInfo` is unavailable, the crash-recovery library persists a bounded list of uncaught Java/Kotlin crash timestamps before delegating to the existing exception handler. Two recent markers within 24 hours can trigger the recovery prompt.
- Each imported record includes timestamp, exit reason, process name, PID, status, importance, sampled PSS/RSS, and Android's human-readable description when supplied.
- Records are de-duplicated using the persistent `ApplicationExitInfo.timestamp` cursor, following the pattern used by FireCrasher and other Android crash reporters.
- Uncaught Java/Kotlin exceptions are written with their stack traces before the previous default exception handler is invoked.
- When Android supplies a trace through `ApplicationExitInfo.getTraceInputStream()`, ExambroDX saves a bounded copy (up to 1 MiB) in the app-private `files/crash-traces/` directory. On Android 12+ this may be a raw native tombstone protobuf; it is not rendered as text in the Logs tab.
- Android may return no trace stream. Exit metadata is still recorded when that happens.
- The log file is bounded to 256 KiB. Clearing diagnostic logs also removes locally saved trace files.

## Recovery-to-logs flow

1. The separate `:crash-recovery` launcher router detects two consecutive main-process crashes using Android exit history on API 30+, or the narrower uncaught Java/Kotlin fallback on API 29.
2. The dedicated, non-exported `CrashRecoveryActivity` displays the recovery popup.
3. Pressing `CONTINUE` opens `MainActivity` with the Logs tab selected.
4. The Logs tab refreshes from the local diagnostic store, where the previous process-exit report was imported during `Application.onCreate()`.

The recovery library remains independent of the app's diagnostic-log implementation. The hand-off is a documented intent extra; there is still one installed app and one APK.

## Repeated-crash recovery

- The library contributes `CrashRecoveryEntryActivity` as the app's launcher entry point.
- On API 29, the entry Activity installs a chained uncaught-exception handler before launching the main Activity. The fallback can detect uncaught Java/Kotlin exceptions only; it cannot classify native crashes, ANRs, force-stops, or OS process kills. Markers are bounded to eight entries and expire from consideration after 24 hours.
- On API 30+, the entry Activity reads `ActivityManager.getHistoricalProcessExitReasons()` before launching `MainActivity`; on API 29 it evaluates the persisted uncaught-exception markers. This means a crash during MainActivity initialization cannot bypass the next-launch recovery check.
- The library filters records to the main application process and evaluates the two newest unhandled process-exit events after the feature baseline. It carries PID into the policy and reconciles same-PID records that arrive within a 30-second window, retaining a crash classification when one of those records is a Java/native crash. This handles the API 36 emulator artifact where the same PID appeared first as `REASON_CRASH` and shortly afterward as `REASON_EXCESSIVE_RESOURCE_USAGE`.
- ANRs, normal exits from a different process instance, exits from other processes, and history predating the feature baseline do not count toward the repeated-crash popup. The short same-PID reconciliation window is a compatibility heuristic; PID reuse inside that window remains a limitation to monitor on physical devices.
- A dedicated, non-exported `CrashRecoveryActivity` hosts the popup. It is a separate Activity component in the same installed app and APK.
- Android has already terminated a crashed process, so the app cannot display its own Activity dialog inside that dead process. This is an app-managed recovery popup on the next foreground launch, not Android's system-owned crash dialog.

## Reference implementation notes

- **FlClash:** useful reference for separating app/core log streams, preserving log levels, and ensuring in-app logs remain available to refresh/export.
- **FireCrasher:** useful reference for reading abnormal previous-process exits, checking timestamps, de-duplicating historical records, and escalating recovery without looping.
- **Sentry:** useful reference for structured exception events, stack traces, and startup-crash persistence. Its Android tombstone integration demonstrates how Android 12+ native tombstone data can enrich crash reports.

## References

- [Android Developers: ApplicationExitInfo](https://developer.android.com/reference/android/app/ApplicationExitInfo)
- [Android Developers: ActivityManager.getHistoricalProcessExitReasons](https://developer.android.com/reference/android/app/ActivityManager#getHistoricalProcessExitReasons(java.lang.String,int,int))
- [FireCrasher documentation](https://osama-raddad.github.io/FireCrasher)
- [Sentry Android Native Crash Reporting (Tombstones)](https://docs.sentry.io/platforms/android/configuration/tombstones/)
- [Sentry SDK: Start-Up Crash Detection](https://develop.sentry.dev/sdk/telemetry/errors)
- [Android Developers: Analyze a stack trace](https://developer.android.com/studio/debug/stacktraces)
