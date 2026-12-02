# Diagnostic logs and crash reports

## Purpose

ExambroDX provides a dedicated **Logs** tab so a tester can inspect diagnostics after returning to the app following a crash. The log store is local to the application and does not upload data to a server.

## What is recorded

The current implementation records selected application events, including:

- Activity startup.
- HTTPS navigation attempts by hostname (not the full URL).
- Top-level navigation blocked by the URL policy.
- TLS navigation failures.
- Safe Browsing blocks.
- Uncaught Java/Kotlin exceptions, including their stack traces.

The uncaught-exception handler writes the crash report and then delegates to Android's previous default handler. It does not swallow the exception or attempt to keep a crashed process running.

## What is not recorded

The Logs tab is **not a system-wide Logcat viewer**. Ordinary Android applications do not have unrestricted access to the device's system log buffer. The tab displays only events explicitly recorded by ExambroDX and uncaught exceptions handled by its process-level handler.

Native process termination signals, abrupt power loss, force-stop, and failures that occur before the handler is installed might not produce a saved crash entry. Use Android Studio Logcat or an Android bug report for those cases.

## Repeated-crash recovery dialog

On the first launch after this feature is installed, ExambroDX records a baseline timestamp so older Android process-exit history is not counted. After that, it checks Android's historical process exit records on each launch.

- Two consecutive process crashes trigger a recovery dialog on the next launch.
- Java/Kotlin crashes and native crashes are counted.
- A non-crash process exit resets the consecutive-crash count; ANRs are not counted as crashes.
- The dialog offers **View logs**, **Export report**, and **Dismiss**.
- After the dialog is shown, the crash streak is reset so a later incident can be detected independently.

Android terminates the process when it crashes, so ExambroDX cannot display its own Activity dialog inside the already-terminated process. The recovery dialog appears when the user opens the app again after the second crash. Android may separately show its own system crash notification/dialog.

The detector uses `ActivityManager.getHistoricalProcessExitReasons()` and only processes exit records newer than its saved timestamp. The exit history is limited to the most recent 32 records.

## Using the Logs tab

1. Launch ExambroDX.
2. Select **Logs** in the top tab row.
3. Select **Refresh** to reload the saved entries.
4. Select **Export** to share the current text log with a maintainer.
5. Select **Clear** to delete the app-private diagnostic history.

The log file is stored in the application's private internal files directory. It is not exposed as a public file and is not sent over the network.

## Storage and privacy

- The log is bounded to approximately 256 KiB; older entries are trimmed when the limit is exceeded.
- The app records the hostname for a navigation event, not the full URL, query string, or fragment.
- Export is user-initiated through Android's share sheet.
- Logs can contain exception messages and stack traces. Review the exported text before sharing it publicly.
- Clearing the logs deletes the locally stored diagnostic history.

## Reproducing and investigating a crash

1. Install the same build whose source revision is being investigated.
2. Reproduce the action that causes the force close.
3. Relaunch ExambroDX and open **Logs**.
4. Refresh and export the report if a crash entry exists.
5. Identify the exception class and first application stack frame, then compare its file and line number against the exact source revision used to build the APK.

For crashes that do not leave an entry, reproduce while connected to Android Studio and inspect **View > Tool Windows > Logcat**. Filter for the app process and inspect the fatal exception and stack trace.

## References

- [Android Developers: Crashes](https://developer.android.com/topic/performance/issues/crash)
- [Android Studio: View logs with Logcat](https://developer.android.com/studio/debug/logcat)
- [Android Developers: Analyze a stack trace](https://developer.android.com/studio/debug/stacktraces)
