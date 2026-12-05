# ExambroDX Architecture

## 1. High-level structure

```text
┌──────────────────────────────────────────────────────────┐
│                 Kotlin Android Application               │
│                                                          │
│  Native UI / lifecycle / app state / navigation          │
│       ├── Java Android framework adapters                │
│       ├── Compose UI (planned)                            │
│       ├── Flutter + Dart UI (planned)                     │
│       │                                                   │
│       └── Browser Engine Boundary                         │
│              └── GeckoView (active primary renderer)      │
│                                                          │
│  Native interop facade                                   │
│       ├── Rust core (planned JNI/C ABI)                   │
│       ├── C++ NDK module (only when justified)            │
│       └── Go Proctor Version (separate product boundary)  │
└──────────────────────────────────────────────────────────┘
```

On this development branch, MainActivity now hosts GeckoView as its active renderer. The former System WebView integration has been removed from the Activity. The branch is not release-ready until session restoration, TLS/error-state parity, and physical-device validation are complete.

## 2. Module ownership

### Kotlin Android host

Owns application lifecycle, navigation coordination, state, preferences, Android permissions, intents, document picker, and browser-engine selection.

### Java adapters

Own narrowly scoped Android framework compatibility work. Kotlin remains the application orchestration layer.

### Browser engine boundary

The browser engine boundary must expose a small, engine-neutral contract for loading a validated URL, back/forward, reload/stop, progress, navigation state, errors, and lifecycle.

- **GeckoView:** active renderer. One process-scoped `GeckoRuntime`; Activity-owned `GeckoSession` and `GeckoView`.
- **Fallback:** none is configured on this branch. Do not silently hot-swap engines during an active session because cookies, storage, and page state are not portable.
- If GeckoView cannot start or a page fails, expose a clear error state; do not imply that a second engine can transparently resume the exam.

### Rust core

Candidate responsibilities: URL normalization, allowlist matching, configuration validation, and deterministic policy logic. Keep APIs small and data-oriented.

### C++ NDK module

Reserved for a measured native requirement such as a platform-independent parser or performance-critical routine. Do not create a second browser engine or duplicate Rust logic merely to use C++.

### Go Proctor Version

Go belongs to the separate Proctor Version boundary. Its deployment model and service contract must be specified independently; do not introduce an unrequested local HTTP daemon into the Student app.

## 3. UI composition

Kotlin is the single owner of application navigation and shared session state. Compose and Flutter may own distinct screen surfaces, but neither may become a competing source of truth.

- Compose hosts native Android screens and can embed Android Views through the supported interop APIs.
- Flutter is integrated through Add-to-App and communicates with Kotlin through a versioned platform-channel contract.
- GeckoView remains a native Android View hosted by Kotlin/Compose, not a browser engine owned by Flutter.
- UI transitions must preserve a versioned, serializable state contract. Avoid duplicating navigation stacks.

## 4. Native boundaries

- Kotlin/Java to Rust: JNI or generated bindings; prefer a narrow, versioned interface.
- Kotlin/Java to C++: Android NDK + JNI, with CMake.
- Go is assigned to the Proctor Version; do not bundle its runtime into Student until a concrete requirement is approved.
- Avoid frequent tiny cross-language calls; batch data at boundaries.
- Never pass passwords, exam answers, or full page contents into native modules unless a documented product requirement exists.

## 5. Browser security model

- Accept only explicitly supported URL schemes; HTTPS is the default and HTTP is rejected.
- Validate the initial URL and every top-level navigation, including redirects, using exact hostname matching.
- Keep TLS errors fail-closed; never offer a proceed-through-certificate-error action.
- Keep JavaScript enabled only because modern exam sites require it; do not expose privileged native JavaScript bridges.
- Do not enable file access from arbitrary local paths.
- Use Android's system document picker for user-selected attachments; pass only user-granted content URIs to the active engine.
- Mediate camera/microphone and other web permissions through native UI and deny by default.
- Mediate downloads through an explicit user-visible policy.
- Provide confirmation-gated website-data clearing for the active engine.
- Do not claim that top-level navigation allowlisting is a complete subresource firewall.

## 6. Focus mode

Fullscreen is a presentation feature, not a security boundary.

Screen pinning is user-controlled. Stronger Lock Task Mode requires a device configured by an authorized device owner / DPC. The app must explain the active mode and must not pretend it can universally block system navigation on unmanaged devices.

Screenshot protection can use Android window flags, but it is not a complete defense against external cameras or all device-level capture paths.

## 7. Local-only data

Persist only user preferences and explicitly necessary local state. Do not store exam credentials, answers, or browsing history as an analytics dataset. Provide a clear action to erase local browser data for whichever engine was used.

## 8. Build targets

- Android minSdk: 29 (Android 10).
- compileSdk: 37; targetSdk: 36.
- Android Gradle Plugin: 9.1.1; Gradle: 9.3.1; JDK: 17.
- Native ABI: arm64-v8a.
- GeckoView: pinned Mozilla Stable ABI-specific artifact; see [GeckoView Integration](GECKOVIEW_INTEGRATION.md).
- C++: Android NDK / CMake only for a measured requirement.
- Rust: Android aarch64 target, built as a shared library for the app.
- Go: Proctor Version boundary, separately specified.
