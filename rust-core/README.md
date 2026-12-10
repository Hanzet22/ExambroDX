# Rust policy core

This crate contains deterministic, platform-independent URL and exact-host policy logic for the ExambroDX Student Version.

## Implemented

- HTTPS URL parsing with the standards-aware Rust `url` crate.
- Rejects unsupported schemes, credentials, and non-default ports.
- Validates hostname-only allowlist entries.
- Exact hostname matching for top-level navigation; subdomains are not implicitly trusted.
- Unit tests for normalization, invalid inputs, and exact-host behavior.

Run locally:

```sh
cargo fmt --manifest-path rust-core/Cargo.toml --all -- --check
cargo clippy --manifest-path rust-core/Cargo.toml --all-targets -- -D warnings
cargo test --manifest-path rust-core/Cargo.toml
```

## Android integration boundary

The C ABI is now called through the C++ JNI bridge by `NativeExamUrlPolicy`. Kotlin `ExamUrlPolicy` remains the fail-safe fallback if either native library cannot load or a JNI call fails. The Android NDK cross-build and end-to-end behavior still require a green CI run and physical-device validation before the native path is treated as verified.

Target Android ABI: `aarch64-linux-android` (`arm64-v8a`). No network service, credential handling, exam-answer processing, or page-content ingestion belongs in this crate.
