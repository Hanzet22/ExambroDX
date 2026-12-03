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

The Kotlin `ExamUrlPolicy` remains the active runtime implementation until an Android NDK/JNI build is reproducible and the Rust behavior is proven equivalent with shared test vectors. Do not switch the runtime to Rust before that gate passes.

Target Android ABI: `aarch64-linux-android` (`arm64-v8a`). No network service, credential handling, exam-answer processing, or page-content ingestion belongs in this crate.
