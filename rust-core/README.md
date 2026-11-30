# Rust core

This directory will contain the Rust library for platform-independent logic.

Initial candidates:
- URL normalization and validation.
- Local allowlist / navigation policy.
- Configuration parsing and validation.

Target: Android aarch64 (arm64-v8a), exposed through a narrow JNI or C ABI.

No Rust HTTP server is planned.
