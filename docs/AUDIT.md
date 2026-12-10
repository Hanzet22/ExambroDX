# ExambroDX Repository Technical Audit

> **Repository:** [`Hanzet22/ExambroDX`](https://github.com/Hanzet22/ExambroDX)
> **Audit Method:** Direct inspection via GitHub API (`gh api` / `gh`) across all **31 branches**, **28 pull requests**, and **GitHub Actions CI runs** (no local clone).
> **Baseline Commit (`main`):** `e57fe49607727af98f6868814b07f873b7840e0d`
> **Audit Date:** 2026-12-06

---

## Executive Summary

ExambroDX is an Android exam browser built primarily in **Kotlin** (`minSdk = 29` on `main`, `31` on `feature/ux-ui`; `targetSdk = 36`, `compileSdk = 37`, AGP 9.1.1 / Gradle 9.3.1), with **Android System WebView** as the shipping renderer and **GeckoView 161** isolated to the `ci` product flavor. Across its 31 branches, the repository also contains **Jetpack Compose** UI (`feature/ux-ui`), a **Rust** URL-policy core (`rust-core/`), a **C++ JNI bridge** (`app/src/main/cpp/`), a **Flutter Add-to-App** diagnostics module (`flutter_module_source/`), and **Python / ManimPY** scripts (`scripts/exambrodx_intro.py` and `feature/python-animation-runtime`).

**Top Critical Findings:**
1. **~25.6 MB of Font & Raw Asset Bloat:** `assets/fonts/` (13.1 MB, including `.woff2` webfonts, variable TTFs, and READMEs) duplicates `app/src/main/res/font/` (13.1 MB), where `paperlogy_*.ttf` alone consumes ~11.5 MB across 9 weights (~1.28 MB each). Raw working files also sit inside `app/src/main/res/values/Foto buat mipmap/`.
2. **Cold-Start Main-Thread I/O:** `ExambroDXApplication.onCreate()` synchronously invokes `DiagnosticLogStore.install()`, which reads `ApplicationExitInfo`, writes up to 1 MiB tombstones, and trims logs on the main thread. `crash-traces/` is never pruned.
3. **Broken `tools` Flavor in CI:** `Android CI` passes on `main` (8/8 recent runs), but fails on `feature/ux-ui` and `feature/system-private-dns-rust-policy` at the optional Flutter `tools` flavor build/upload steps (`-PincludeFlutterTools=true`).
4. **Redundant C++ JNI Shim & Per-Navigation Host Re-Parsing:** `native_policy_bridge.cpp` copies every allowed host `jstring` into `std::vector<std::string>` on every navigation check, and Rust `edx_allows_main_frame_navigation` re-parses every allowlist entry from scratch on every call.

---

## 1. Application Performance

### Observed Issues
1. **Synchronous Startup I/O (`ExambroDXApplication.kt` → `DiagnosticLogStore.kt`):**
   - `ExambroDXApplication.onCreate()` calls `DiagnosticLogStore.install(applicationContext)` on the main thread.
   - On Android 11+ (API 30+), `importHistoricalExits()` synchronously queries `ActivityManager.getHistoricalProcessExitReasons(..., 32)`, streams up to `MAX_TRACE_BYTES` (1 MiB) per exit to `filesDir/crash-traces/`, and calls `write()` which reads/rewrites the entire 256 KB log file (`file.readText().takeLast(MAX_BYTES)`) inside `synchronized(lock)`.
   - `formatTimestamp()` allocates a new `SimpleDateFormat` instance on every `write()` call.
2. **Synchronous View-Tree Font Traversal (`MainActivity.kt`):**
   - `applyNativeTypeface(root, selectedTypefaceResource())` calls `ResourcesCompat.getFont()` synchronously and recursively walks every `ViewGroup` child on the UI thread.
3. **JNI/FFI Marshalling Overhead (`native_policy_bridge.cpp` & `rust-core/src/lib.rs`):**
   - `NativeExamUrlPolicy.allowsMainFrameNavigation()` converts `Set<String>` to `Array<String>` on every call.
   - `native_policy_bridge.cpp` allocates `std::vector<std::string>` and copies every host via `GetStringUTFChars`, then Rust `edx_allows_main_frame_navigation` allocates a `HashSet` and calls `parse_allowed_host(entry)` on every allowlist entry per navigation event.
4. **Unconditional Multi-ABI Rust Compilation (`feature/ux-ui/app/build.gradle.kts`):**
   - `buildRustPolicy` runs `cargo ndk -t arm64-v8a -t x86_64` for every build, even when building the single-ABI `device` (`arm64-v8a`) or `ci` (`x86_64`) flavor.
5. **GeckoView vs. WebView Runtime (`GeckoViewBrowserEngine.kt`):**
   - `GeckoRuntime` initializes a full Gecko process (`libxul.so`), incurring higher cold-start memory and CPU overhead than system WebView (which is why GeckoView is rightly kept in `ciImplementation` only).

### Recommendations
- Dispatch `DiagnosticLogStore.importHistoricalExits()` and file writes/trims to a single-threaded background executor (`Dispatchers.IO` or `Executors.newSingleThreadExecutor()`), and use `java.time.format.DateTimeFormatter` (thread-safe, zero per-call allocation).
- Pre-compile/cache the normalized allowlist in Rust (or pass an opaque handle / sorted normalized slice) so navigation checks do a single `parse_initial_url` + `HashSet::contains` lookup.
- Gate `cargo ndk` target ABIs by the active Gradle flavor (`device` → `arm64-v8a`, `ci` → `x86_64`).

---

## 2. Sources of Application Bloat

Repository size measurements from the GitHub git tree:
- **`main`:** 172 files, **25.86 MB** (`app/src/main/res`: 13,123.0 KB; `assets`: 13,095.7 KB)
- **`feature/ux-ui`:** 232 files, **26.79 MB** (`app/src/main/res`: 13,786.7 KB; `assets`: 13,095.7 KB)

| Bloat Source | Branch(es) | Measured Impact | Notes |
|---|---|---|---|
| **Duplicate `assets/fonts/`** | `main`, `feature/ux-ui`, etc. | **13,095.7 KB (~12.8 MB)** | Mirrors `res/font/` and includes unused `.woff2` webfonts, variable TTFs, `OFL.txt`, and `README.md` files. |
| **9-Weight `paperlogy_*.ttf` in `res/font/`** | `main`, `feature/ux-ui`, etc. | **~11.5 MB** (~1.28 MB/file) | `paperlogy_thin.ttf` through `paperlogy_black.ttf` (9 weights). Most UIs only need Regular, Medium, and Bold. |
| **Raw Mipmap Working Files** | `main` | Non-standard resource dir | `app/src/main/res/values/Foto buat mipmap/DX photo (abaikan ini, Fokus ke File 2)` & `New Project 8 [515B5FD].png`. |
| **GeckoView 161 AAR** | `main` (`ci` flavor only) | **+198.94 MiB** on ARM64 APK | AAR is 238.16 MiB (499.3 MiB uncompressed native libs across 3 ABIs). ARM64 WebView APK: 12.40 MiB vs. with GeckoView: 211.34 MiB. |
| **Release Minification Disabled on `main`** | `main` | Larger DEX & resources | `isMinifyEnabled = true` and `isShrinkResources = true` are configured in `feature/ux-ui/app/build.gradle.kts`, but missing on `main`. |
| **Unpruned `crash-traces/` Directory** | `main`, `feature/ux-ui` | Up to 1 MiB per native crash | `DiagnosticLogStore.persistSystemTrace()` never deletes old `.pb`/`.trace` files. |
| **Optional Embedded Python / Manim Wheels** | `feature/python-animation-runtime` (PR #9) | High native `.so` footprint | Bundling CPython 3.13 + `manimpango` / Cairo / Pango native wheels on-device adds tens of MBs of native libraries for intro animations. |

### Recommendations
1. Remove `assets/fonts/` from the Android packaging path (or move attribution/source fonts outside `assets/` if needed only for documentation) — saves **~12.8 MB** immediately.
2. Trim `res/font/paperlogy_*.ttf` to 2–3 essential weights (Regular, Medium, Bold) or subset to Latin/Indonesian glyphs — saves **~7.5–9 MB**.
3. Remove `app/src/main/res/values/Foto buat mipmap/` and backport `isMinifyEnabled = true` + `isShrinkResources = true` to `main`.
4. Add a retention cap (e.g., keep at most the 5 newest files) to `filesDir/crash-traces/` in `DiagnosticLogStore`.
5. Keep ManimPY as an **offline/CI asset generator** (`scripts/exambrodx_intro.py` → pre-rendered MP4/WebP/Lottie) rather than embedding CPython + Manim into the Android APK.

---

## 3. Heap Memory Leaks & Lifecycle Risks

### Observed Findings
1. **`GeckoRuntimeProvider` Activity Context Retention (`GeckoViewBrowserEngine.kt` on `main`):**
   - `BrowserEngineFactory.createProduction(this)` passes `MainActivity` (`this`) to `GeckoViewBrowserEngine(context)`.
   - `GeckoRuntimeProvider.get(context)` stores a process-wide singleton `@Volatile private var instance: GeckoRuntime? = null` created via `GeckoRuntime.create(context, settings)`. Passing an `Activity` context instead of `context.applicationContext` risks pinning the first `MainActivity` instance for the entire process lifetime across configuration changes.
2. **File Picker Callback / Activity Reference Lifecycle (`MainActivity.kt` & `WebViewBrowserEngine.kt`):**
   - `MainActivity` properly nulls `pendingFileCallback` and calls `browserEngine.destroy()` in `onDestroy()`, and `WebViewBrowserEngine.destroy()` clears `pendingFileResult`, `client`, `webChromeClient`, `webViewClient`, removes the `WebView` from its parent, and calls `webView.destroy()`.
   - However, if `MainActivity` is recreated on rotation, `WebView` state is lost and recreated from scratch; any in-flight `clearWebsiteData` callback (`CookieManager.getInstance().removeAllCookies`) captures `this@MainActivity` in `runOnUiThread` without checking `isDestroyed || isFinishing`.
3. **Diagnostic Log String Growth (`DiagnosticLogStore.kt` & `MainActivity.kt`):**
   - `DiagnosticLogStore.read()` loads up to 256 KB into a single `String`, and `MainActivity.logOutput` sets it on a selectable `TextView` inside a `ScrollView` (creating large `Spannable`/`StaticLayout` allocations on the UI thread).
4. **JNI / C++ Bridge (`native_policy_bridge.cpp`):**
   - `GetStringUTFChars` / `ReleaseStringUTFChars` are properly paired and local `jstring` references from `GetObjectArrayElement` are released (`DeleteLocalRef` — verify full loop cleanup), so there are no global ref leaks, though large `allowed_hosts` arrays create temporary local ref table pressure if >512 entries without `EnsureLocalCapacity`.
5. **Flutter Add-to-App Engine (`flutter_module_source/lib/main.dart`):**
   - `HybridDiagnosticsPage.dispose()` properly unregisters `ExambroFlutterApi.setUp(null)` and checks `if (!mounted) return;`. On the Android host side, ensure any `FlutterEngine` is cached in `FlutterEngineCache` or explicitly `destroy()`ed when the diagnostics screen closes to avoid ~30–50 MB Dart VM / Skia heap retention.

---

## 4. Where Rust Is Implemented & Recommendations for Future Implementation

### Current Implementation
Rust is implemented in `rust-core/` (`exambrodx-policy-core`, edition 2021, `crate-type = ["cdylib", "rlib"]`) on branches `feature/rust-url-policy-core`, `feature/system-private-dns-rust-policy`, `feature/ux-ui`, and `Brands/Mipmap-Logo` (not yet merged to `main`):
- **`rust-core/Cargo.toml`:** Minimal dependency footprint (`url = "=2.5.7"`).
- **`rust-core/src/lib.rs`:**
  - `parse_initial_url()`: Enforces `https`, port `443`, no userinfo/whitespace/backslash/percent-encoded authority, WHATWG domain canonicalization, and rejects IPv4/IPv6/decimal/hex IP literals (`127.0.0.1`, `2130706433`, `0x7f000001`, `[::1]`).
  - `parse_allowed_host()` & `allows_main_frame_navigation()`: Exact-host allowlist matching (no wildcard or implicit subdomain trust), with explicit IDNA2003 vs. WHATWG sharp-s (`faß.de`) test coverage.
  - `edx_allows_main_frame_navigation()`: `#[no_mangle] pub unsafe extern "C"` FFI entrypoint consumed by `native_policy_bridge.cpp`.

### Recommendations for Future Rust Implementation
1. **Eliminate the C++ JNI Shim (`native_policy_bridge.cpp`):** Use the Rust `jni` crate (or UniFFI) directly in `rust-core` to export `Java_org_exambrodx_security_NativeExamUrlPolicy_*`, removing `libexambrodx_policy_bridge.so`, CMake, and double string copying.
2. **`.edx` Package Verification & Cryptography:** Move `EdxPackageCodec` / `EdxExamDocument` signature verification (Ed25519 via `ed25519-dalek`), canonical JSON hashing, and anti-replay nonce/timestamp validation into `rust-core` so Proktor and Android share identical deterministic verification logic.
3. **Stateful Allowlist Handle:** Store the normalized `HashSet<String>` in Rust behind an opaque handle or cached snapshot to avoid O(N) host re-parsing on every `shouldOverrideUrlLoading` call.
4. **Build Isolation:** Keep `rust-core` optional or ABI-filtered in Gradle so `device` builds only compile `aarch64-linux-android` and `ci` builds only compile `x86_64-linux-android`.

---

## 5. Python Programs & ManimPY

Python appears in two distinct roles across the repository:

1. **Offline/CI Media & Build Tooling (`main`, `feature/ux-ui`, `feature/manim-intro-animation`, GeckoView branches):**
   - `scripts/exambrodx_intro.py`: Standalone Manim (`Scene` subclass `ExambroDXIntro`) generating the ExambroDX logo/title intro animation. Executed by `.github/workflows/manim-intro.yml` (Ubuntu 24.04, Python 3.12, `manim -qm --format=mp4`, `ffprobe` validation) — **13/13 recent CI runs succeeded**.
   - `scripts/generate_intro_sfx.py` (`feature/ux-ui`, `feature/system-private-dns-rust-policy`): Generates original intro audio effects muxed with the Manim render.
   - `scripts/ci/inspect-geckoview-aar.py` & `scripts/ci/compare-geckoview-apk-size.py` (`main` & GeckoView branches): CI preflight scripts inspecting GeckoView AAR native ABIs, manifest `minSdk`, and APK size deltas.
2. **Experimental Embedded Python Runtime (`feature/python-animation-runtime`, PR #9 [OPEN]):**
   - `app/src/main/python/exambrodx_animation.py` & `tests/python/test_exambrodx_animation.py`.
   - `scripts/manim_android/audit-native-wheels.py`: Audits Android `arm64-v8a` API 31 CPython 3.13 wheels (`numpy`, `pillow`, `manimpango`, etc.) for AArch64 ELF machine type and **16 KB page-size (`PT_LOAD >= 0x4000`) alignment**.
   - `scripts/manim_android/patch-manimpango-pkg-config.py` & `patch-python-pkgconfig.py`.

### Recommendation
- **Do not merge embedded CPython/Manim into the shipping APK.** ManimPY is designed for desktop/CI rendering (`scripts/exambrodx_intro.py`). Pre-render the intro in CI (via `manim-intro.yml`) to a lightweight MP4/WebP/Lottie asset rather than shipping CPython 3.13 + Cairo/Pango native wheels in the Android app.

---

## 6. Structure of Kotlin, Jetpack Compose, Flutter, and C++

| Stack | Branches Present | Structure & Key Files | Assessment |
|---|---|---|---|
| **Kotlin (Core & Platform)** | All branches (`main` is pure Kotlin/Java Views) | `app/src/{main,ci,device,debug}/java/org/exambrodx/` — clean `BrowserEngine` abstraction (`WebViewBrowserEngine` on `device`, `GeckoViewBrowserEngine` on `ci`), `platform/` (`AppPinning`, `ObscuredTouchPolicy`, `AccessibilityContrast`, `WebViewSettingsAdapter.java`), `security/` (`ExamUrlPolicy`), `DiagnosticLogStore`. | Well-structured separation of `ci` vs `device` flavors; `main` stays lean without Compose/Rust/Flutter. |
| **Jetpack Compose** | `feature/ux-ui`, `feature/system-private-dns-rust-policy`, `Brands/Mipmap-Logo` | `ExambroBrowserScreen.kt` (bottom `NavigationBar`, `AndroidView` wrapping `browserView`), `ExamSessionActivity.kt` + `ExamSessionScreen.kt` (timer, question state via `rememberSaveable`), `AppearanceTheme.kt`. | Good unidirectional state flow in `ExamSessionScreen`; however, `feature/ux-ui` bumps `minSdk` from `29` to `31` and adds GMS `play-services-code-scanner:16.1.0` (breaks GMS-free devices). |
| **Flutter (Add-to-App)** | `Brands/Mipmap-Logo`, `feature/ux-ui`, `feature/ux-ui-mipmap-manim-intro`, `feature/system-private-dns-rust-policy` | `flutter_module_source/` (`pubspec.yaml` Dart `>=3.12.0`, `pigeons/messages.dart` defining `ExambroHostApi` & `ExambroFlutterApi`, `lib/main.dart` `HybridDiagnosticsPage`). Conditionally linked via `toolsImplementation` (`-PincludeFlutterTools=true`). | Clean Pigeon contract (`ExamSnapshot` v1), but currently **breaks `Android CI`** on `feature/ux-ui` and `feature/system-private-dns-rust-policy` at the `tools` flavor build/upload steps. |
| **C++ (JNI Bridge)** | `Brands/Mipmap-Logo`, `feature/ux-ui`, `feature/system-private-dns-rust-policy` | `app/src/main/cpp/CMakeLists.txt` + `native_policy_bridge.cpp` (`exambrodx_policy_bridge` linking `exambrodx_policy_core` + `log`). `cpp-engine/README.md` is a placeholder. | Purely a thin JNI-to-C-FFI wrapper for `rust-core`; redundant if `rust-core` exports JNI directly. |

---

## 7. Anti-Cheat System Recommendations

### Current Controls Observed
- **Navigation & URL Isolation:** `ExamUrlPolicy` / `rust-core` (HTTPS-only, port 443, exact-host allowlist, no IP literals/wildcards/subdomains) + `WebViewSettingsAdapter.java` (no `@JavascriptInterface`, no `file://`/`content://` access, `MIXED_CONTENT_NEVER_ALLOW`, Safe Browsing enabled).
- **UI & Input Integrity:** `ObscuredTouchPolicy.kt` (rejects `FLAG_WINDOW_IS_OBSCURED` / `FLAG_WINDOW_IS_PARTIALLY_OBSCURED` touches), `AppPinning.kt` (`startLockTask()` user-controlled screen pinning).
- **Network Awareness:** `SystemDnsStatus.kt` (read-only Private DNS status reporting).
- **Design Proposal (`ANTIGRAVITY-CHEATS`):** `docs/ANTIGRAVITY_CHEATS.md` outlines Kerckhoffs-compliant defense-in-depth (Ed25519 Proktor-signed session tokens, signing-certificate verification, key separation).

### Prioritized Recommendations
1. **Window & Screen Capture Protection (`FLAG_SECURE`):** Set `WindowManager.LayoutParams.FLAG_SECURE` on `MainActivity` and `ExamSessionActivity` during active exams to block screenshots, screen recording, and non-secure virtual displays.
2. **Signed Exam Sessions (Ed25519 in `rust-core`):** Implement the `docs/ANTIGRAVITY_CHEATS.md` Ed25519 session-token verification with `exp`/`iat` bounds, single-use session nonces, and server-side allowlist pinning so students cannot edit allowed hosts locally during an exam.
3. **Lifecycle & Focus Telemetry (Privacy-Preserving):** Record `onStop` / `onWindowFocusChanged(false)` / split-screen / multi-window transitions (`isInMultiWindowMode`) as signed session events (rather than silently failing) for Proktor review.
4. **Play Integrity / Hardware Key Attestation (Server-Verified):** For high-stakes exams, integrate Play Integrity API (optional, server-verified) to detect rooted/emulator/repackaged environments without relying on easily patched local self-checks.
5. **Replace GMS Code Scanner:** `play-services-code-scanner:16.1.0` in `feature/ux-ui` fails on devices without Google Play Services; prefer CameraX + ZXing/Rust QR decoding (`QrCodeDecoder.kt`) for consistent exam-link scanning.
6. **Lock-Task Enforcement:** When managed via Device Owner / MDM in institutional deployments, pair `AppPinning` with `DevicePolicyManager.setLockTaskPackages()` so pinning is non-user-exitable during proctored sessions.

---

## 8. Branches, PRs & CI Runs Summary

- **Branches (31 total):** `main`, `ANTIGRAVITY-CHEATS`, `Brands/Mipmap-Logo`, `Webview/Gecko-Implementatiom`, `accessibility/android-wcag-audit`, `docs/repo-audit` (this audit), plus 25 `feature/*` and `fix/*` branches (many GeckoView/crash-recovery branches already merged into `main` via PRs #17–#28 and can be pruned).
- **Pull Requests (28 total):**
  - **Merged (22):** PRs #3–#8, #12, #14–#28 (culminating in PR #28 integrating `BrowserEngine` + GeckoView CI preflight into `main`).
  - **Open (4):** PR #1 (`feature/system-private-dns-rust-policy` → `feature/ux-ui`), PR #2 (`feature/ux-ui` → `main`), PR #9 (`feature/python-animation-runtime` → `feature/ux-ui`), PR #11 (`feature/rust-url-policy-core` → `feature/ux-ui`).
  - **Closed without merge (2):** PR #10, PR #13.
- **CI Runs (last 50 runs):**
  - `main`: **Passing** (`Android CI` run `47602801247` succeeded).
  - `Manim Intro Render`: **13/13 passing**.
  - `feature/ux-ui` & `feature/system-private-dns-rust-policy`: **`Android CI` failing** at `Build optional Flutter tools flavor` / `Upload optional Flutter tools APK` (causing downstream `x86_64 crash recovery` matrix jobs to be skipped).
