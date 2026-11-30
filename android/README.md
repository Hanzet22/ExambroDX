# ExambroDX Android application

## Current baseline
- Kotlin native Activity and browser lifecycle.
- Java WebView settings adapter and Android System WebView.
- minSdk 31 (Android 12), compile/target SDK 36.
- HTTPS-only top-level navigation on the default port.
- Exact-host allowlist, stored locally.
- Safe Browsing enabled, TLS errors cancelled, mixed content disabled.
- Local file/content access disabled; no JavaScript-to-native bridge.
- Read-only Private DNS status from Android `LinkProperties`.
- All hostname resolution remains delegated to Android's system resolver.
- Rust URL policy is exposed through a narrow JNI facade with Kotlin fallback.
- ARM64 shared library is packaged from `app/src/main/jniLibs/arm64-v8a`.

## Build
Use JDK 17, Gradle 8.13, Android SDK 36, NDK 28.2.13676358, Rust stable,
and cargo-ndk:
```sh
cargo test --manifest-path rust-core/Cargo.toml
cargo install cargo-ndk --locked
cargo ndk -t arm64-v8a -o app/src/main/jniLibs build --release --manifest-path rust-core/Cargo.toml
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Only top-level navigation is checked. Subresources remain handled by WebView and
the remote site. Managed Lock Task Mode requires authorized device-owner/DPC
provisioning; fullscreen and screen pinning are not equivalent to kiosk security.
