# Rust core

The Rust crate owns deterministic URL policy and builds as
`libexambrodx_policy.so` for Android `aarch64-linux-android` / `arm64-v8a`.

## Responsibilities
- Parse HTTPS URLs with the standards-aware `url` crate.
- Normalize hostnames and validate bare allowlist entries.
- Apply exact-host matching for top-level navigation.
- Reject credentials, unsupported schemes, non-default ports, and malformed hosts.

The JNI boundary accepts only a URL and newline-delimited hostnames. It does not
receive exam credentials, answers, cookies, page text, or file contents.

## Android integration
- Kotlin facade: `org.exambrodx.security.RustUrlPolicy`.
- JNI symbol: `Java_org_exambrodx_security_RustUrlPolicy_nativeAllowsMainFrameNavigation`.
- ABI: `arm64-v8a`.
- Gradle packages the library from `app/src/main/jniLibs/arm64-v8a`.
- Kotlin falls back to `ExamUrlPolicy` if native loading fails.

This crate is not a DNS resolver. It must never create DNS sockets, configure DNS,
or bypass Android Private DNS. Hostname resolution remains owned by Android.

## Build
```sh
cargo test --manifest-path rust-core/Cargo.toml
cargo install cargo-ndk --locked
cargo ndk -t arm64-v8a -o app/src/main/jniLibs build --release --manifest-path rust-core/Cargo.toml
gradle :app:assembleDebug
```
