# Rust core

Platform-independent policy library for ExambroDX. This crate currently owns deterministic URL parsing and exact-host navigation decisions; Kotlin remains the active Android runtime implementation until native integration is built and validated.

## URL policy

The first module uses the standards-aware Rust `url` parser rather than string splitting or substring matching.

- Parse an initial HTTPS URL and return its canonical URL, normalized ASCII hostname, and effective port.
- Accept only the HTTPS default port (443).
- Reject userinfo, whitespace/control ambiguity, backslashes, unsupported schemes, non-default ports, IP literals, and malformed domain labels.
- Validate hostname-only allowlist entries; reject schemes, paths, ports, wildcards, userinfo, query strings, fragments, and trailing-dot aliases.
- Match top-level navigation by exact hostname. Allowing `example.com` does not allow `login.example.com`.

Internationalized domain names are canonicalized to ASCII IDNA form by the URL parser. Allowlist values should be stored in that canonical form by the platform adapter.

## Build and test

From the repository root:

```sh
cargo test --manifest-path rust-core/Cargo.toml
cargo clippy --manifest-path rust-core/Cargo.toml --all-targets -- -D warnings
cargo fmt --manifest-path rust-core/Cargo.toml -- --check
```

## Android boundary

Target triple: `aarch64-linux-android` (`arm64-v8a`). The Android adapter exposes only the URL and hostname list through a narrow JNI method. Kotlin remains the fail-closed fallback if the shared library is missing or the JNI call fails. Build the arm64 library from the repository root with `CARGO_NDK_PLATFORM=31 cargo ndk -t arm64-v8a -o app/src/main/jniLibs build --manifest-path rust-core/Cargo.toml --release`. The Android CI cross-compiles this library before assembling the APK; runtime behavior still requires physical-device testing.

The Rust module must not receive credentials, exam answers, cookies, page text, or file contents. No HTTP server or background service is part of this crate.
