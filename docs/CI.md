# Android CI

The repository uses GitHub Actions to continuously validate the Android application. CI is a feedback mechanism; it does not define project completion or prevent ongoing implementation.

## Workflow

Workflow file: `.github/workflows/android-ci.yml`

Triggers:
- Pushes to `main`
- Pull requests
- Manual run through GitHub Actions (`workflow_dispatch`)

Toolchain:
- JDK 17 (Temurin)
- Android SDK installed on the hosted runner
- Gradle 8.13 provisioned by `gradle/actions/setup-gradle`
- Android Gradle Plugin 8.13.2
- Kotlin Android plugin 2.2.21
- Compile / target SDK 36; minimum SDK 31

The project currently does not commit a Gradle Wrapper. The workflow therefore provisions Gradle 8.13 and invokes `gradle` directly. When a verified Gradle Wrapper is added, update the workflow to validate and use that wrapper.

## Validation tasks

The workflow runs the Rust policy unit tests, cross-compiles the Rust shared library for Android ARM64, then runs:

```sh
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --stacktrace

# Android emulator instrumentation
gradle :app:connectedDebugAndroidTest --no-daemon --stacktrace
```

The workflow verifies that `libexambrodx_policy.so` exists under the ARM64 JNI library directory and is packaged into the debug APK, then uploads the unsigned debug APK before starting emulator instrumentation. It also runs Android instrumentation tests on an API 35 x86_64 Google APIs emulator, including checks for scrollable native controls kept separate from the WebView content region, the Stop control, focused-fullscreen enter/exit behavior, Activity recreation (active-session URL/host, `FLAG_SECURE`, and saved focus-mode state), WebView settings, and URL-policy behavior. The emulator uses software rendering and TCG fallback options to reduce dependence on hosted-runner graphics/KVM support. The emulator exercises the Kotlin fallback because the shipped native library is ARM64-only; JNI loading must still be verified on an ARM64 Android device.

On every run, test and lint reports are uploaded when present. The debug APK is uploaded immediately after successful build/package verification, before emulator instrumentation starts. Therefore, an emulator boot or instrumentation failure does not suppress an APK that was already built successfully.

## Current boundaries

- This workflow builds the Android debug variant only.
- Emulator instrumentation is automated; it is not a substitute for physical ARM64 device validation.
- It does not sign a release APK, publish to an app store, or deploy to a server.
- It does not claim physical-device validation or complete exam-site compatibility.
- Rust is compiled for `aarch64-linux-android` and packaged for `arm64-v8a`.
- C++ and Go remain reserved modules and are not represented as implemented or tested features.
- A failed CI run is diagnostic input. Development can continue while the underlying issue is investigated and corrected. New commits on the same branch no longer cancel an active validation run; GitHub may keep the newest pending run queued behind it.


## SDK setup correction

The v3 \`android-actions/setup-android\` action defaults to requesting the legacy SDK package \`tools\`. Google no longer serves that package. This repository overrides the action input to install \`platform-tools\` only, then explicitly installs \`platforms;android-36\` and \`build-tools;36.0.0\`.

## Emulator software CPU fallback

The instrumentation job explicitly sets ANDROID_I_WANT_MY_TCG=yes. Standard GitHub-hosted Linux runners may not expose KVM acceleration; without this setting, the emulator runner can pass -accel off and Android Emulator refuses to start unless TCG software CPU emulation is explicitly enabled. The boot timeout is 900 seconds; the runner uses the Google APIs image, software rendering, no window/audio/boot animation, and TCG fallback. This is a slower infrastructure fallback, not a change to the app runtime.

## WebView failure handling

The app checks for an available Android System WebView provider before creating the browser surface and has a renderer-termination fallback. These paths are implemented defensively, but the current emulator workflow does not deliberately uninstall or disable the platform WebView provider to force an outage. Provider-absence and renderer-crash behavior still require controlled validation on a dedicated test image/device; do not disable the provider on a normal daily-use device.
