# Android Emulator Runtime Testing

## Purpose

The existing Android CI workflow builds ExambroDX, uploads the debug APK, and then its dependent `emulator-runtime` job downloads that exact APK and boots a headless Android Emulator to exercise the repeated-crash recovery path. The goal is to catch runtime failures that compilation, lint, and local JVM unit tests cannot detect, especially a crash after pressing **Continue**.

Workflow job: `.github/workflows/android-ci.yml` → `emulator-runtime`

Test driver: `scripts/ci/android-emulator-crash-recovery.sh`

## What the emulator test does

1. Installs the freshly built debug APK (`org.exambrodx`).
2. Launches ExambroDX and triggers two controlled process crashes with Android's shell Activity Manager command.
3. Launches the app again so the launcher router can inspect Android process-exit history.
4. Dumps the UI hierarchy and verifies the recovery dialog title plus **View logs** and **Continue** actions.
5. Taps **View logs** and verifies that the diagnostic log viewer appears.
6. Returns to the recovery dialog, clears the intentional-crash Logcat entries, and taps **Continue**.
7. Checks that the application process remains alive, `MainActivity` is present, its **Diagnostic logs** tab is visible, and the post-Continue Logcat contains no fatal crash signature.
8. Captures Logcat, crash-buffer output, activity state, UI hierarchy, and screenshots. The workflow uploads these as an artifact even when the test fails.

The two deliberately triggered crashes are retained separately in `logcat-induced-crashes.txt`. The logcat captured after pressing Continue is cleared immediately before the tap so intentional test crashes do not create false positives in the Continue check.

## CI environment

- GitHub-hosted `ubuntu-latest` x64 runner
- Android Emulator API 36, `google_apis` system image, x86_64
- `reactivecircus/android-emulator-runner@v2`
- KVM enabled for hardware acceleration
- JDK 17 and Gradle 8.13
- Headless rendering via `-no-window -gpu swiftshader_indirect`

The emulator runner action creates/boots the AVD and executes the test script after the device is ready. The script uses ADB and Android's UI hierarchy dump to find buttons by their visible text instead of relying on fixed screen coordinates.

## Failure artifacts

The `emulator-runtime` job uploads `exambrodx-emulator-diagnostics-<run_id>` for 14 days. Useful files:

| Artifact | Purpose |
| --- | --- |
| `logcat-failure-full.txt` | Full device Logcat when the script fails |
| `logcat-failure-crash-buffer.txt` | Android crash buffer, including Java/native crash records |
| `logcat-induced-crashes.txt` | The two intentional crashes used to test recovery |
| `logcat-after-continue.txt` | Isolated log output after tapping Continue |
| `screenshot-recovery-dialog.png` | Recovery popup screenshot |
| `screenshot-logs-viewer.png` | Diagnostic log viewer screenshot |
| `screenshot-after-continue.png` | Screen after continuing |
| `window-after-continue.xml` | Confirms the Logs tab is visible after Continue |
| `window-*.xml` | UI hierarchy dumps for button/text and layout inspection |
| `activity-*.txt` | Activity/task state from dumpsys |
| `adb-devices.txt`, `android-api.txt` | Runner device information |

Start diagnosis with `logcat-after-continue.txt` for the reported CONTINUE failure. Then inspect `logcat-failure-crash-buffer.txt`, the screenshot, and the activity dump.

## Local reproduction

With an Android Emulator or a USB-connected test device available and ADB authorized:

```bash
gradle :app:assembleDebug --no-daemon
adb install -r app/build/outputs/apk/debug/app-debug.apk
bash scripts/ci/android-emulator-crash-recovery.sh
```

The script deliberately crashes the app process twice. Run it only against a disposable test installation, not a live exam session.

## Scope and limitations

- This is an emulator integration/smoke test, not proof that every physical Android device behaves identically.
- Emulator API 36 does not replace testing the app on the minimum supported API 31 or the actual itel/Android hardware.
- The test validates the recovery dialog, diagnostic viewer, and Continue handoff. It does not test every browser/WebView feature, hardware-specific behavior, OEM process management, or all ANR/native tombstone conditions.
- Android's process-exit history and trace availability can differ by OS version and device implementation.
- A successful CI run means this defined scenario passed on the selected emulator image; physical-device verification remains required before release.

## References

- [GitHub-hosted runners](https://docs.github.com/en/actions/reference/runners/github-hosted-runners)
- [ReactiveCircus Android Emulator Runner](https://github.com/ReactiveCircus/android-emulator-runner)
- [Android Emulator](https://developer.android.com/studio/run/emulator)
- [Android ADB](https://developer.android.com/tools/adb)
- [Android Logcat](https://developer.android.com/tools/logcat)
- [Android instrumented tests](https://developer.android.com/training/testing/instrumented-tests)
- [GitHub Actions artifacts](https://docs.github.com/en/actions/using-workflows/storing-workflow-data-as-artifacts)
