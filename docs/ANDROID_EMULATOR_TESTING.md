# Android Emulator Runtime Testing

## Purpose

The Android CI workflow builds the ABI-isolated APKs, uploads the x86_64 CI APK, and then its dependent `emulator-runtime` matrix downloads that exact APK and boots headless Android Emulators on API 29 and API 36 to exercise repeated-crash recovery. The goal is to catch runtime failures that compilation, lint, and local JVM unit tests cannot detect, especially a crash after pressing **Continue**.

Workflow job: `.github/workflows/android-ci.yml` → `emulator-runtime`

Test driver: `scripts/ci/android-emulator-crash-recovery.sh`

## Deterministic crash injection

The test uses `CrashTestReceiver`, declared only in `app/src/debug/AndroidManifest.xml` and implemented under `app/src/debug/java`. The receiver runs in the application's main process and throws an uncaught exception when the CI-only action `org.exambrodx.action.CI_CRASH` is broadcast to its explicit component.

This is intentional: `adb shell am crash <package>` may select an isolated WebView renderer process when one is active. That does not reliably create a process-exit record for ExambroDX itself. The debug-only receiver makes the test target deterministic and is not merged into release APKs.

## What the emulator test does

1. Installs the freshly built x86_64 CI APK (`org.exambrodx.ci`).
2. Launches ExambroDX and triggers two controlled uncaught exceptions in the app's main process, verifying a distinct process PID for each launch.
3. On API 30+, saves Android's `dumpsys activity exit-info` output and verifies two distinct PIDs with Java/native crash reasons. On API 29, verifies that one persisted uncaught-exception marker does not show the recovery prompt, then that the second marker does. API 29 fallback coverage is limited to uncaught Java/Kotlin exceptions; it cannot detect native crashes, ANRs, force-stops, or OS process kills.
4. Launches the app again so the launcher router can inspect Android process-exit history or the API 29 fallback markers.
6. Dumps the UI hierarchy and verifies the recovery dialog title plus **View logs** and **Continue** actions.
7. Taps **View logs** and verifies that the diagnostic log viewer appears.
8. Returns to the recovery dialog, clears the intentional-crash Logcat entries, and taps **Continue**.
9. Checks that the application process remains alive, `MainActivity` is present, its **Diagnostic logs** tab is visible, and the post-Continue Logcat contains no fatal crash signature.
10. Captures Logcat, crash-buffer output, activity state, exit-info, UI hierarchy, and screenshots. The workflow uploads these as an artifact even when the test fails.

## CI environment

- GitHub-hosted `ubuntu-latest` x64 runner
- Android Emulator API 29 and API 36, `google_apis` system images, x86_64
- `reactivecircus/android-emulator-runner@v2`
- KVM enabled for hardware acceleration
- JDK 17 and Gradle 8.13
- Headless rendering via `-no-window -gpu swiftshader_indirect`

## Failure artifacts

Each `emulator-runtime` matrix job uploads `exambrodx-emulator-diagnostics-<run_id>-api-<api_level>` for 14 days.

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

With an Android Emulator or a USB-connected test device available and ADB authorized, build the x86_64 CI flavor and install `app/build/outputs/apk/ci/debug/app-ci-debug.apk` before running the script. The script is designed for the CI emulator environment and deliberately crashes the test process twice.

The script deliberately crashes the app process twice. Run it only against a disposable test installation, not a live exam session.

## Scope and limitations

- The crash-injection receiver is debug-build-only and is not included in release APKs.
- This is an emulator integration/smoke test, not proof that every physical Android device behaves identically.
- Emulator API 29 and API 36 cover the configured minimum and a modern platform, but do not replace testing on actual ARM64 hardware.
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
