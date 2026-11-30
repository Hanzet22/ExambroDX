# ExambroDX Python Animation Runtime

## Scope

This change introduces an embedded Python 3.11 runtime and a narrow Kotlin-to-Python bridge. The selected Android ABI is arm64-v8a, matching the current product target and minSdk 31.

The first runtime milestone proves that Python is bundled in the APK, starts on demand, and returns a validated declarative animation plan to the Android host. The initial demo uses the Android-native renderer; ManimCE remains a separately gated backend.

## Architecture

- **Host:** Kotlin/Android owns lifecycle, UI, rendering, and output.
- **Runtime:** Chaquopy 17.2 embeds CPython 3.11 for ARM64.
- **Python API:** app/src/main/python/exambrodx_animation.py contains trusted, bundled animation-plan functions.
- **Bridge:** PythonAnimationRuntime initializes Python lazily and calls only named module functions. It does not expose eval, exec, arbitrary module imports, or a WebView bridge.
- **Native backend:** AnimationPlanView renders the bounded plan using Android Canvas and Android property animations.
- **Manim backend:** remains experimental until its native dependency stack is proven on Android ARM64.

## ManimCE 0.22.1 dependency audit

The audit uses the pinned upstream [ManimCE v0.22.1 pyproject](https://github.com/ManimCommunity/manim/blob/v0.22.1/pyproject.toml). It declares Python >=3.11 and these direct runtime requirements:

| Requirement | Classification | Android ARM64 / Chaquopy disposition |
| --- | --- | --- |
| av >=15.0 | Native extension | No compatible cp311 Android ARM64 wheel verified; requires a Chaquopy-compatible PyAV + FFmpeg build |
| beautifulsoup4 >=4.12 | Pure Python | Candidate; resolve a universal wheel |
| click >=8.0 | Pure Python | Candidate; resolve a universal wheel |
| cloup >=2.0.0 | Pure Python | Candidate; resolve a universal wheel |
| decorator >=5.1.0 | Pure Python | Candidate; resolve a universal wheel |
| isosurfaces >=0.1.1 | Pure Python | Candidate; resolve a universal wheel |
| manimpango >=0.7.0,<1.0.0 | Cython/native binding | No compatible cp311 Android ARM64 wheel verified; needs Pango stack port |
| mapbox-earcut >=1.0.0 | Native C++ extension | No compatible cp311 Android ARM64 wheel verified; a third-party cp314 wheel is not usable by Python 3.11 |
| moderngl-window >=2.0.0 | Python window/context layer with platform-specific dependencies | Desktop window backends need replacement or disabling for Android |
| moderngl >=5.7.0,<6.0.0 | Native graphics extension | No compatible Android ARM64 wheel or Android GLES context backend verified |
| networkx >=2.6 | Pure Python | Candidate; resolve a universal wheel |
| numpy >=2.1 | Native numerical extension | Chaquopy public index lists cp311 ARM64 builds only up to 1.26.2 in the audited index; these do not satisfy Manim's NumPy 2.1 minimum |
| pillow >=11.0 | Native image extension | Candidate cp311 Android ARM64 wheel found; verify codecs and runtime behavior |
| pycairo >=1.14,<2.0.0 | Native Cairo binding | No compatible Android ARM64 wheel verified; requires Android Cairo/Pixman build |
| pydub >=0.22.0 | Pure Python wrapper | Candidate as Python code, but audio workflow still depends on a usable FFmpeg/PyAV path |
| pygments >=2.17 | Pure Python | Candidate; resolve a universal wheel |
| rich >=12.0.0 | Pure Python | Candidate; resolve a universal wheel |
| scipy >=1.13.0 | Native numerical extension | Chaquopy audited public index did not provide a cp311 ARM64 build meeting this minimum |
| screeninfo >=0.7.0 | Platform-sensitive display enumeration | Desktop monitor discovery is not an Android window API; replace with Android display metrics where needed |
| skia-pathops >=0.9.0 | Native extension | No compatible cp311 Android ARM64 wheel verified |
| srt >=3.0.0 | Pure Python | Candidate; resolve a universal wheel |
| svgelements >=1.9.0 | Pure Python | Candidate; resolve a universal wheel |
| tqdm >=4.21.0 | Pure Python | Candidate; resolve a universal wheel |
| typing-extensions >=4.12.0 | Pure Python | Candidate; resolve a universal wheel |
| watchdog >=2.0.0 | Platform-specific file observer | Desktop observer backends are not required by the Android app; do not include without a defined use case |

The upstream metadata also declares audioop-lts >=0.2.1 only for Python 3.13+, so it is not required for the selected Python 3.11 runtime. Optional extras (Dear PyGui, JupyterLab/notebook and Typst) are excluded from the Android runtime.

### Wheel audit notes (2026-11-30)

- Chaquopy 17.2 supports Python 3.11 and ARM64. Its Python 3.11 build machine must also provide Python 3.11.
- Chaquopy 17.x uses binary-wheel pip installation for package requirements. A desktop manylinux_aarch64 or Termux linux_aarch64 wheel is not an Android wheel and must not be treated as compatible.
- The Chaquopy index has NumPy cp311 ARM64 wheels, but the audited versions do not satisfy ManimCE's NumPy 2.1 floor. SciPy's audited listing likewise does not provide a cp311 ARM64 version meeting the 1.13 floor.
- A Pillow 11.0.0 cp311 Android 24 ARM64 wheel was found; this is a candidate, not device validation.
- Chaquopy maintainer guidance in [issue #1307](https://github.com/chaquo/chaquopy/issues/1307) says ordinary Termux-built native wheels are not directly supported. A community workaround repackaged native libraries and manually bundled FFmpeg; it is not a supported drop-in build recipe.

Not verified means no compatible public wheel was confirmed in the inspected indexes; it does not prove no private or third-party build exists. A wheel filename is not sufficient evidence that all ELF dependencies load successfully inside the APK. Resolve and pin a complete Android wheelhouse before enabling a package.

## Concrete native porting blockers

1. **Cairo / Pixman:** build against Android NDK and Bionic, with target headers and target-only pkg-config metadata. Do not let host Linux libraries leak into target link flags.
2. **Pango / HarfBuzz / GLib / FriBidi:** ManimPango is a Cython binding over Pango. Port the text stack and its transitive libraries, then implement app-readable font discovery and configuration. Android Canvas fonts do not automatically populate Pango's font map. Test fallback, right-to-left text and complex scripts.
3. **EGL / OpenGL:** Manim's ModernGL stack is desktop-oriented. Android exposes EGL and OpenGL ES. A working Android GLES context, shader compatibility, framebuffer render and pixel readback must be demonstrated before enabling this backend.
4. **FFmpeg / PyAV:** compile FFmpeg for Android and build PyAV against the exact target headers and shared libraries. Package compatible SONAMEs and transitive native libraries; test required codecs, muxers, audio and timestamps. Review FFmpeg redistribution obligations for the chosen configuration.
5. **ABI / page size:** verify Python ABI, ARM64 ABI, ELF dependencies, C++ runtime consistency, 16 KB page-size compatibility and APK native-library alignment. Chaquopy's own 16 KB support does not guarantee every third-party wheel is compatible.

## Hybrid architecture

- **Primary renderer:** Android Canvas / Views and the Android animation clock. It is available without Manim, FFmpeg or network access.
- **Scene contract:** versioned declarative plans with a strict allowlist of operations, bounded durations, text-size limits and cancellation.
- **Experimental Manim backend:** separate module/flavor. Start with a restricted geometry-only offscreen Cairo scene, then add Pango text, then video/audio only after native dependency tests pass. Do not call a restricted or patched build full ManimCE.
- **Output:** keep live native rendering on Android. Evaluate MediaCodec/MediaMuxer separately for local video output; they are not a drop-in PyAV replacement for arbitrary Manim scenes.
- **Fallback:** if the experimental backend is unavailable or fails validation, use the Android-native renderer.

## Security boundaries

Python is an embedded interpreter, not a security sandbox. Only application-bundled and trusted Python modules may execute. Do not load scripts from WebView pages, remote URLs, exam content, user-selected documents, or downloaded files.

The bridge accepts a short title and returns a small JSON plan with an allowlisted operation set and bounded durations. It does not grant Python direct network access, arbitrary filesystem access, or access to WebView JavaScript.

Rendering runs on the Android animation system and must remain lightweight. More expensive scene generation must run off the UI thread, use app-private cache locations, enforce memory/time/output limits, and be cancelled with the owning Android lifecycle. These controls are resource and API boundaries, not a sandbox for hostile Python code.

## Build and validation

The Android CI runner provides JDK 17, Android SDK 36, Gradle 8.13, and host Python 3.11. Python unit tests run separately from the Android build. CI is a validation signal and a source of diagnostics, not a reason to stop implementation work.

## Next milestones

1. Complete embedded interpreter packaging and Kotlin-to-Python runtime validation.
2. Add instrumentation coverage for runtime startup and Python-to-Kotlin plan exchange.
3. Build a repeatable Android native dependency toolchain for Cairo/Pango and numerical packages.
4. Add Manim compatibility incrementally only after each dependency and scene is demonstrated on physical ARM64 devices.