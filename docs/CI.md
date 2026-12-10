# Android CI

The repository uses GitHub Actions to continuously validate the Android application. CI is a feedback mechanism; it does not define project completion or prevent ongoing implementation.

## Workflow

Workflow file: `.github/workflows/android-ci.yml`

Triggers:
- Pushes to `main` and `feature/ux-ui` when Android, Flutter, Rust, build configuration, scripts, or the workflow itself changes
- Pull requests
- Manual run through GitHub Actions (`workflow_dispatch`)

Toolchain:
- JDK 17 (Temurin)
- Android SDK installed on the hosted runner
- Gradle 8.14.8 provisioned by `gradle/actions/setup-gradle`
- Android Gradle Plugin 8.13.2
- Kotlin Android plugin 2.2.21
- Rust stable + `cargo-ndk`, target `aarch64-linux-android`
- Android NDK 27.2.12479018 + CMake 3.22.1
- Compile / target SDK 36; minimum SDK 31

The project currently does not commit a Gradle Wrapper. The workflow therefore provisions Gradle 8.14.8 and invokes `gradle` directly. When a verified Gradle Wrapper is added, update the workflow to validate and use that wrapper.

## Validation tasks

The workflow first checks Rust formatting, Clippy, and unit tests, then cross-compiles the Rust policy core for arm64-v8a. CMake builds the C++ JNI bridge against the Rust shared library. Android standard debug/release tests and package-size checks run before Flutter 3.47.8 is bootstrapped for analysis, widget tests, and the optional diagnostics flavor.

```sh
gradle \
  :app:testStandardDebugUnitTest \
  :app:lintStandardDebug \
  :app:assembleStandardDebug \
  :app:assembleStandardRelease \
  :app:bundleStandardRelease \
  --no-daemon --stacktrace

gradle -PincludeFlutterTools=true :app:assembleToolsRelease --no-daemon --stacktrace
```

The standard flavor is the lightweight browser distribution and excludes the Flutter engine. The tools flavor is compiled in a separate Gradle invocation with `-PincludeFlutterTools=true`, which opts into the generated Flutter module. The standard artifacts are uploaded even if the optional tools build later fails. CI reports APK/AAB sizes and uploads the standard debug APK, standard release APK, standard release AAB, and test/lint reports.

## Current boundaries

- The workflow builds and validates standard debug/release outputs plus the optional tools release variant.
- The release APK is currently unsigned; this workflow does not publish to an app store or deploy to a server.
- It does not claim physical-device validation or complete exam-site compatibility.
- Rust policy logic is called through a narrow C ABI and C++ JNI adapter. Kotlin retains a fallback path if native libraries cannot load.
- Go is excluded from the Student Version and reserved for a future Proctor Version.
- CI success verifies the build/test environment, not physical-device behavior. TalkBack, Switch Access, font scaling, and real-device WebView behavior still need manual validation.
- A failed CI run is diagnostic input. Development can continue while the underlying issue is investigated and corrected.


## SDK setup correction

The v3 \`android-actions/setup-android\` action defaults to requesting the legacy SDK package \`tools\`. Google no longer serves that package. This repository overrides the action input to install \`platform-tools\` only, then explicitly installs \`platforms;android-36\` and \`build-tools;36.0.0\`.
