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
- Compile / target SDK 36; minimum SDK 29

The project currently does not commit a Gradle Wrapper. The workflow therefore provisions Gradle 8.13 and invokes `gradle` directly. When a verified Gradle Wrapper is added, update the workflow to validate and use that wrapper.

## Validation tasks

The workflow runs app unit tests, crash-recovery unit tests, device-flavor lint, and builds both ABI-isolated debug variants. It verifies that the ARM64 device APK and x86_64 CI APK do not contain unexpected native ABIs.

The x86_64 emulator runtime test runs on Android API 29 and API 36. API 29 validates the persisted uncaught-exception fallback; API 36 validates Android's historical process-exit API. Reports, APKs, and per-API emulator diagnostics are uploaded as separate artifacts.

## Current boundaries

- This workflow builds separate ARM64 device and x86_64 CI debug variants.
- It does not sign a release APK, publish to an app store, or deploy to a server.
- It does not claim physical-device validation or complete exam-site compatibility.
- Native Rust, C++, and Go compilation will be added to CI when those modules have real build targets and integration points.
- A failed CI run is diagnostic input. Development can continue while the underlying issue is investigated and corrected.


## SDK setup correction

The v3 \`android-actions/setup-android\` action defaults to requesting the legacy SDK package \`tools\`. Google no longer serves that package. This repository overrides the action input to install \`platform-tools\` only, then explicitly installs \`platforms;android-36\` and \`build-tools;36.0.0\`.
