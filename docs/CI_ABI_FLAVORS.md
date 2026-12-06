# Android ABI-isolated build flavors

ExambroDX uses two application flavors so emulator-only validation never changes the shipping ABI:

| Flavor | Application ID | ABI filter | Purpose |
| --- | --- | --- | --- |
| `device` | `org.exambrodx` | `arm64-v8a` | Device builds and the production ARM64 target |
| `ci` | `org.exambrodx.ci` | `x86_64` | Debug-only Android Emulator crash-recovery validation |

## Build commands

```bash
gradle :app:assembleDeviceDebug
gradle :app:assembleCiDebug
gradle :app:testDeviceDebugUnitTest
gradle :crash-recovery:testDebugUnitTest
```

The CI workflow uploads both APKs separately. The x86_64 emulator job installs only
`app-ci-debug.apk`; it never substitutes that APK for the ARM64 device artifact.
The CI application ID suffix keeps the test installation distinct from the app ID.

The debug-only crash receiver remains in `src/debug` and is not part of release
builds. The emulator script uses the CI package ID when triggering and inspecting
the intentional process crashes.

An empty native-library directory is valid for the current pure Android/JVM app
payload. If native libraries are added later, the workflow checks that each APK
contains no ABI outside its flavor's allowlist.
