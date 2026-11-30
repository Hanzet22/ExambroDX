# ExambroDX Python Animation Runtime

## Scope

This change embeds Python 3.13 with Chaquopy 17.2 and adds a narrow Kotlin-to-Python bridge. The app targets Android ARM64 (arm64-v8a), minSdk 31.

The Android-native renderer is the primary rendering path. Python now also imports pinned NumPy, SciPy and Pillow Android wheels at runtime. This is a scientific/image dependency foundation, not yet a full ManimCE installation.

## Architecture

- **Host:** Kotlin/Android owns lifecycle, UI, rendering and output.
- **Runtime:** Chaquopy 17.2 embeds CPython 3.13 for ARM64.
- **Scientific/image dependencies:** NumPy 2.5.4, SciPy 1.18.1 and Pillow 13.0.0 are bundled from the Py Extra Wheels Android wheel index.
- **Python API:** app/src/main/python/exambrodx_animation.py contains trusted, bundled animation-plan functions and a native dependency import probe.
- **Bridge:** PythonAnimationRuntime initializes Python lazily and calls only named module functions. It does not expose eval, exec, arbitrary module imports, or a WebView bridge.
- **Native backend:** AnimationPlanView renders the bounded plan using Android Canvas and Android property animations.
- **Manim backend:** remains experimental until its remaining native dependency stack is ported and tested.

## ManimCE 0.22.1 dependency audit

The audit uses the pinned upstream [ManimCE v0.22.1 pyproject](https://github.com/ManimCommunity/manim/blob/v0.22.1/pyproject.toml). It declares Python >=3.11. For Python 3.13, it requires NumPy >=2.1 and SciPy >=1.15.0, plus audioop-lts >=0.2.1.

| Requirement | Classification | Android ARM64 / Chaquopy disposition |
| --- | --- | --- |
| av >=15.0 | Native extension | No compatible Android ARM64 wheel verified; requires a Chaquopy-compatible PyAV + FFmpeg build |
| audioop-lts >=0.2.1 | Python-version conditional native module | Python 3.13 requires it; Android ARM64 wheel not yet verified |
| beautifulsoup4 >=4.12 | Pure Python | Candidate; resolve a universal wheel |
| click >=8.0 | Pure Python | Candidate; resolve a universal wheel |
| cloup >=2.0.0 | Pure Python | Candidate; resolve a universal wheel |
| decorator >=5.1.0 | Pure Python | Candidate; resolve a universal wheel |
| isosurfaces >=0.1.1 | Pure Python | Candidate; resolve a universal wheel |
| manimpango >=0.7.0,<1.0.0 | Cython/native binding | No compatible Android ARM64 wheel verified; needs Pango stack port |
| mapbox-earcut >=1.0.0 | Native C++ extension | No compatible cp313 Android ARM64 wheel verified in inspected indexes |
| moderngl-window >=2.0.0 | Python window/context layer with platform-specific dependencies | Desktop window backends need replacement or disabling for Android |
| moderngl >=5.7.0,<6.0.0 | Native graphics extension | No compatible Android ARM64 wheel or Android GLES context backend verified |
| networkx >=2.6 | Pure Python | Candidate; resolve a universal wheel |
| numpy >=2.1 | Native numerical extension | NumPy 2.5.4 cp313 Android ARM64 wheel available from Py Extra Wheels; bundled and import-probed |
| pillow >=11.0 | Native image extension | Pillow 13.0.0 cp313 Android ARM64 wheel available from Py Extra Wheels; bundled and import-probed |
| pycairo >=1.14,<2.0.0 | Native Cairo binding | No compatible Android ARM64 wheel verified; requires Android Cairo/Pixman build |
| pydub >=0.22.0 | Pure Python wrapper | Candidate as Python code, but audio workflow still depends on a usable FFmpeg/PyAV path |
| pygments >=2.17 | Pure Python | Candidate; resolve a universal wheel |
| rich >=12.0.0 | Pure Python | Candidate; resolve a universal wheel |
| scipy >=1.15.0 (Python 3.13) | Native numerical extension | SciPy 1.18.1 cp313 Android ARM64 wheel available from Py Extra Wheels; bundled and import-probed |
| screeninfo >=0.7.0 | Platform-sensitive display enumeration | Desktop monitor discovery is not an Android window API; replace with Android display metrics where needed |
| skia-pathops >=0.9.0 | Native extension | No compatible cp313 Android ARM64 wheel verified |
| srt >=3.0.0 | Pure Python | Candidate; resolve a universal wheel |
| svgelements >=1.9.0 | Pure Python | Candidate; resolve a universal wheel |
| tqdm >=4.21.0 | Pure Python | Candidate; resolve a universal wheel |
| typing-extensions >=4.12.0 | Pure Python | Candidate; resolve a universal wheel |
| watchdog >=2.0.0 | Platform-specific file observer | Desktop observer backends are not required by the Android app; do not include without a defined use case |

### Wheel source and verification notes (2026-11-30)

- Chaquopy 17.2 supports Python 3.13, ARM64 and minSdk 24. Python 3.13 is 64-bit only and is a better baseline for Android 16 KB page-size compatibility.
- NumPy 2.5.4 (cp313, android_24_arm64_v8a), SciPy 1.18.1 (cp313, android_26_arm64_v8a) and Pillow 13.0.0 (cp313, android_24_arm64_v8a) were found in the Py Extra Wheels index. SciPy's published build matrix reports ARM64 numerical checks; this is upstream wheel evidence, not validation on this app or user's device.
- The wheel index is third-party. Pin exact versions, inspect provenance and native ELF dependencies, and run APK-level import tests before treating these wheels as production-ready.
- Android 16 KB support is not guaranteed by the Python version alone. Every native shared library, including transitive BLAS, Fortran, FreeType, JPEG and PNG libraries, must have compatible ELF alignment and load correctly.
- Chaquopy 17.x pip requirements are installed from binary wheels. Desktop manylinux_aarch64 or Termux linux_aarch64 wheels are not Android wheels.

Not verified means no compatible public wheel was confirmed in the inspected indexes; it does not prove no private or third-party build exists. A wheel filename is not sufficient evidence that all ELF dependencies load successfully inside the APK.

## Concrete native porting blockers

1. **Cairo / Pixman:** build against Android NDK and Bionic, with target headers and target-only pkg-config metadata.
2. **Pango / HarfBuzz / GLib / FriBidi:** ManimPango is a Cython binding over Pango. Port the text stack and transitive libraries, then implement app-readable font discovery and configuration. Test fallback, right-to-left text and complex scripts.
3. **EGL / OpenGL:** Manim's ModernGL stack is desktop-oriented. Android exposes EGL and OpenGL ES. A working Android GLES context, shader compatibility, framebuffer render and pixel readback must be demonstrated before enabling this backend.
4. **FFmpeg / PyAV:** compile FFmpeg for Android and build PyAV against exact target headers and shared libraries. Package compatible SONAMEs and transitive native libraries; test codecs, muxers, audio and timestamps. Review redistribution obligations.
5. **Remaining geometry packages:** build mapbox-earcut and skia-pathops for cp313 Android ARM64, then validate their native dependencies and NumPy ABI.
6. **ABI / page size:** verify Python ABI, ARM64 ABI, ELF dependencies, C++ runtime consistency, 16 KB page-size compatibility and APK native-library alignment.

## Hybrid architecture

- **Primary renderer:** Android Canvas / Views and the Android animation clock. It works without Manim, FFmpeg or network access.
- **Scene contract:** versioned declarative plans with an allowlist of operations, bounded durations, text-size limits and cancellation.
- **Experimental Manim backend:** separate module/flavor. Start with a restricted geometry-only offscreen Cairo scene, then add Pango text, then video/audio only after native dependency tests pass. Do not call a restricted or patched build full ManimCE.
- **Output:** keep live native rendering on Android. Evaluate MediaCodec/MediaMuxer separately for local video output; they are not a drop-in PyAV replacement for arbitrary Manim scenes.
- **Fallback:** if the experimental backend is unavailable or fails validation, use the Android-native renderer.

## Security boundaries

Python is an embedded interpreter, not a security sandbox. Only application-bundled and trusted Python modules may execute. Do not load scripts from WebView pages, remote URLs, exam content, user-selected documents, or downloaded files.

The bridge accepts a short title and returns a small JSON plan with an allowlisted operation set and bounded durations. It does not grant Python direct network access, arbitrary filesystem access, or access to WebView JavaScript.

Rendering runs on the Android animation system and must remain lightweight. More expensive scene generation must run off the UI thread, use app-private cache locations, enforce memory/time/output limits, and be cancelled with the owning Android lifecycle. These controls are resource and API boundaries, not a sandbox for hostile Python code.

## Build and validation

The Android CI runner provides JDK 17, Android SDK 36, Gradle 8.13 and host Python 3.13. Host Python tests import the pinned scientific/image package versions; Android Gradle packages the Android-specific wheels. Physical ARM64 device imports and 16 KB ELF inspection remain required before production enablement.

## Next milestones

1. Validate NumPy/SciPy/Pillow imports inside the installed ARM64 APK.
2. Build and package the missing Manim native dependency stack, starting with Cairo/Pango.
3. Add instrumentation coverage for runtime startup, native imports and Python-to-Kotlin plan exchange.
4. Add Manim compatibility incrementally only after each dependency and scene is demonstrated on physical ARM64 devices.