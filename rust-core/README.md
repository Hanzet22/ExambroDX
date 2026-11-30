# Rust core

This directory will contain the Rust library for platform-independent logic.

Initial candidates:
- URL normalization and validation.
- Local allowlist / navigation policy.
- Configuration parsing and validation.

Target: Android aarch64 (arm64-v8a), exposed through a narrow JNI or C ABI.

No Rust HTTP server is planned.


## First module: URL policy

The Rust core is the intended owner of deterministic, platform-independent policy logic shared by Android integration tests and native callers.

Planned API:
- Parse an HTTPS URL into a normalized host and effective port.
- Validate a hostname-only allowlist entry.
- Decide whether top-level navigation is allowed by exact host match.
- Reject userinfo, unsupported schemes, non-default ports, and malformed hostnames.

Use a standards-aware URL parser. Do not implement URL parsing with string splitting or substring matching. Do not accept credentials, answer data, page text, cookies, or file contents as inputs.

Target triple: \`aarch64-linux-android\` (\`arm64-v8a\`). JNI integration will follow only after a reproducible NDK build and Kotlin fallback behavior are validated. Kotlin's tested policy remains the active runtime implementation until then.
