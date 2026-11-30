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


## Implemented Rust URL-policy crate

The first Rust crate lives in `rust-core/Cargo.toml` and `rust-core/src/lib.rs`.
It implements standards-based HTTPS URL parsing, normalized exact-host allowlist
validation, and top-level navigation decisions. Unit tests cover insecure schemes,
credentials, non-default ports, malformed hosts, and hostname lookalikes.

The crate is a policy library, not a DNS resolver. Android/Kotlin remains responsible
for platform networking and the system WebView. JNI loading is intentionally not
enabled until the Android NDK build and native-library packaging are reproducible.

## Android system DNS and Private DNS

ExambroDX observes the active network's `LinkProperties` to display Android's
Private DNS state. It does not configure DNS servers, create a custom resolver,
or issue DNS-over-HTTPS/DNS-over-TLS requests itself.

- If Private DNS is active in strict mode, Android's resolver enforces the configured
  provider hostname and certificate validation.
- If Private DNS is active in opportunistic mode, Android's resolver handles the
  encrypted-DNS behavior for the network.
- If Private DNS is inactive, the app continues using the system resolver.
- Network changes are observed through `ConnectivityManager`; the callback is
  unregistered when the Activity stops.

The app must not fall back to plaintext/custom DNS when Android reports Private DNS
active. All hostname resolution remains delegated to Android and the system WebView.
