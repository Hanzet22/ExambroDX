# Build and validation pipeline

CI is a feedback mechanism, not a development stop condition. Feature work continues while independent validation jobs run; failures are triaged and fixed as engineering issues rather than treated as a reason to stop development.

## Android pipeline

Workflow: `.github/workflows/android-ci.yml`

The Android workflow:
1. Installs JDK 17, Android SDK 36, Build Tools 36.0.0, and NDK 27.2.12479018.
2. Installs stable Rust and the `aarch64-linux-android` target.
3. Installs `cargo-ndk`.
4. Builds the Rust JNI shared library from `rust-core/` for `arm64-v8a` and places it in `app/src/main/jniLibs/arm64-v8a/`.
5. Runs Android unit tests, lint, and debug APK assembly.
6. Uploads test/lint reports and the unsigned debug APK when produced.

Toolchain:
- JDK 17 (Temurin)
- Android SDK Platform 36
- Android Build Tools 36.0.0
- Android NDK 27.2.12479018
- Stable Rust with `aarch64-linux-android`
- `cargo-ndk` 4.1.2 (pinned)
- Gradle 8.13 (the repository does not yet commit a verified Gradle Wrapper)

## Rust core pipeline

Workflow: `.github/workflows/rust-core.yml`

The host-side Rust workflow runs:
- `cargo fmt -- --check`
- `cargo test`
- `cargo clippy --all-targets -- -D warnings`

The Android workflow separately cross-compiles the JNI library, so a host-only Rust test pass is not treated as proof that Android linking works.

## C++ and Go

C++/NDK and Go are not forced into the current app build. The architecture reserves them for concrete responsibilities that cannot be met cleanly by the existing Kotlin/Rust modules. C++ must not duplicate URL policy or Rust logic. Go must remain an in-process local library, never a daemon or HTTP service. Their integration will be added when a justified module has a defined API, tests, and measurable benefit.

## Current boundaries

- CI builds the Android debug variant only.
- It does not sign a release APK, publish to an app store, or deploy to a server.
- It does not claim physical-device validation or complete exam-site compatibility.
- A successful workflow is useful evidence, not product completion.
- Failed or cancelled runs do not stop independent development tasks.

## SDK setup correction

The v3 `android-actions/setup-android` action defaults to requesting the legacy SDK package `tools`. Google no longer serves that package. This repository overrides the action input to install `platform-tools` only, then explicitly installs `platforms;android-36`, `build-tools;36.0.0`, and the NDK.
