# Android CI

The repository uses GitHub Actions to continuously validate the Android application. CI is a feedback mechanism; it does not define project completion or prevent ongoing implementation.

## Workflow

Workflow file: `.github/workflows/android-ci.yml`

Triggers:
- Pushes to `main`
- Pushes to `Webview/**` development branches
- Pull requests
- Manual run through GitHub Actions (`workflow_dispatch`)

Toolchain:
- JDK 17 (Temurin)
- Android SDK Platform 37
- Android SDK Build Tools 36.0.0
- Gradle 9.3.1 provisioned by `gradle/actions/setup-gradle`
- Android Gradle Plugin 9.1.1
- Kotlin Android plugin 2.2.21 (AGP built-in Kotlin is temporarily disabled during staged migration)
- compileSdk 37; targetSdk 36; minimum SDK 29

The project currently does not commit a Gradle Wrapper. The workflow therefore provisions Gradle 9.3.1 and invokes `gradle` directly. When a verified Gradle Wrapper is added, update the workflow to validate and use that wrapper.

## Validation tasks

The workflow runs:

```sh
gradle :app:testDebugUnitTest :crash-recovery:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --stacktrace
```

On every run, test and lint reports are uploaded when present. A successful build also uploads the unsigned debug APK as the `exambrodx-debug-apk` artifact.

## Current boundaries

- This workflow builds the Android debug variant only.
- It does not sign a release APK, publish to an app store, or deploy to a server.
- It does not claim physical-device validation or complete exam-site compatibility.
- Native Rust, C++, and Go compilation will be added to CI when those modules have real build targets and integration points.
- A failed CI run is diagnostic input. Development can continue while the underlying issue is investigated and corrected.

## SDK setup

The `android-actions/setup-android` action installs `platform-tools` only. The workflow explicitly installs `platforms;android-37.0` and `build-tools;36.0.0`. The emulator runtime test remains on API 36 to exercise the minimum currently supported compile target without requiring an API 37 emulator image.
