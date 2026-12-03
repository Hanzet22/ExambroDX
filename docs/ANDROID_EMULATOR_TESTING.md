# Android Emulator Runtime Testing

## Purpose

The Android CI workflow builds ExambroDX, uploads the debug APK, and then its dependent `emulator-runtime` job downloads that exact APK and boots a headless Android Emulator to exercise the repeated-crash recovery path. The goal is to catch runtime failures that compilation, lint, and local JVM unit tests cannot detect, especially a crash after pressing **Continue**.

Workflow job: `.github/workflows/android-ci.yml` → `emulator-runtime`

Test driver: `scripts/ci/android-emulator-crash-recovery.sh`

## Deterministic crash injection

The test uses `CrashTestReceiver`, declared only in `app/src/debug/AndroidManifest.xml` and implemented under `app/src/debug/java`. The receiver runs in the application's main process and throws an uncaught exception when the CI-only action `org.exambrodx.action.CI_CRASH` is broadcast to its explicit component.

This is intentional: `adb shell am crash <package>` may select an isolated WebView renderer process when one is active. That does not reliably create a process-exit record for ExambroDX itself. The debug-only receiver makes the test target deterministic and is not merged into release APKs.

## What the emulator test does

1. Installs the freshly built debug APK (`org.exambrodx`).
2. Launches ExambroDX and triggers two controlled uncaught exceptions in the app's main process.
3. Waits for the main process PID to exit after each trigger and saves Android's `dumpsys activity exit-info` output.
4. Parses each `ApplicationExitInfo` block and verifies two distinct PIDs with Java/native crash reasons. It does not count Logcat marker occurrences, because one exception can produce multiple matching log lines.
5. Launches the app again so the launcher router can inspect Android process-exit history.
6. Dumps the UI hierarchy and verifies the recovery dialog title plus **View logs** and **Continue** actions.
7. Taps **View logs** and verifies that the diagnostic log viewer appears.
8. Returns to the recovery dialog, clears the intentional-crash Logcat entries, and taps **Continue**.
9. Checks that the application process remains alive, `MainActivity` is present, its **Diagnostic logs** tab is visible, and the post-Continue Logcat contains no fatal crash signature.
10. Captures Logcat, crash-buffer output, activity state, exit-info, UI hierarchy, and screenshots. The workflow uploads these as an artifact even when the test fails.

## CI environment

- GitHub-hosted `ubuntu-latest` x64 runner
- Android Emulator API 36, `google_apis` system image, x86_64
- `reactivecircus/android-emulator-runner@v2`
- KVM enabled for hardware acceleration
- JDK 17 and Gradle 8.13
- Headless rendering via `-no-window -gpu swiftshader_indirect`

## Failure artifacts

The `emulator-runtime` job uploads `exambrodx-emulator-diagnostics-<run_id>` for 14 days.

| Artifact | Purpose |
| --- | --- |
| `logcat-failure-full.txt` | Full device Logcat when the script fails |
| `logcat-failure-crash-buffer.txt` | Android crash buffer, including Java/native crash records |
| `logcat-induced-crashes.txt` | The two intentional main-process crashes |
| `logcat-after-continue.txt` | Isolated log output after tapping Continue |
| `exit-info-after-crash-*.txt` | Android process-exit history after each injected crash; includes PID, process name and reason used by the distinct-process assertion |
| `screenshot-recovery-dialog.png` | Recovery popup screenshot |
| `screenshot-logs-viewer.png` | Diagnostic log viewer screenshot |
| `screenshot-after-continue.png` | Screen after continuing |
| `window-*.xml` | UI hierarchy dumps for text and layout inspection |
| `activity-*.txt` | Activity/task state from dumpsys |
| `adb-devices.txt`, `android-api.txt` | Runner device information |

Start diagnosis with `logcat-after-continue.txt` for the reported CONTINUE failure. Then inspect the crash buffer, exit-info files, screenshot, and activity dump.

## Local reproduction

With an Android Emulator or a USB-connected test device available and ADB authorized:

```bash
gradle :app:assembleDebug --no-daemon
adb install -r app/build/outputs/apk/debug/app-debug.apk
bash scripts/ci/android-emulator-crash-recovery.sh
```

The script deliberately crashes the app process twice. Run it only against a disposable test installation, not a live exam session.

## Scope and limitations

- The crash-injection receiver is debug-build-only and is not included in release APKs.
- This is an emulator integration/smoke test, not proof that every physical Android device behaves identically.
- Emulator API 36 does not replace testing on the minimum supported API 31 or actual itel/Android hardware.
- The test validates the recovery dialog, diagnostic viewer, and Continue handoff. It does not test every browser/WebView feature, hardware-specific behavior, OEM process management, or all ANR/native tombstone conditions.
- Android's process-exit history and trace availability can differ by OS version and device implementation.
- A successful CI run means this defined scenario passed on the selected emulator image; physical-device verification remains required before release.

## References

- [GitHub-hosted runners](https://docs.github.com/en/actions/reference/runners/github-hosted-runners)
- [ReactiveCircus Android Emulator Runner](https://github.com/ReactiveCircus/android-emulator-runner)
- [Android Emulator](https://developer.android.com/studio/run/emulator)
- [Android ADB](https://developer.android.com/tools/adb)
- [Android Logcat](https://developer.android.com/tools/logcat)
- [Android process exit reasons](https://developer.android.com/reference/android/app/ActivityManager#getHistoricalProcessExitReasons(java.lang.String,int,int))
- [GitHub Actions artifacts](https://docs.github.com/en/actions/using-workflows/storing-workflow-data-as-artifacts)
