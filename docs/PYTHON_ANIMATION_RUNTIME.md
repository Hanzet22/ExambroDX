# ExambroDX Python Animation Runtime

## Scope

This change embeds Python 3.13 with Chaquopy 17.2 and adds a narrow Kotlin-to-Python bridge. The product device variant targets Android ARM64 (arm64-v8a), minSdk 31. A separate x86_64 CI flavor runs the same embedded runtime on an Android emulator.

The Android-native renderer is the primary rendering path. The ARM64 device variant bundles NumPy and Pillow. SciPy is installed only in the x86_64 CI flavor until the Manim backend needs it, avoiding an unused large native dependency in the shipped device APK. This is a Python animation foundation, not yet a full ManimCE installation.

## Architecture

- **Host:** Kotlin/Android owns lifecycle, UI, rendering and output.
- **Runtime:** Chaquopy 17.2 embeds CPython 3.13 for ARM64 and x86_64 CI.
- **Scientific/image dependencies:** NumPy 2.3.2 and Pillow 13.0.0 are bundled in the device flavor. SciPy 1.16.1 is bundled in the CI flavor only and is tested there.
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
| numpy >=2.1 | Native numerical extension | NumPy 2.3.2 cp313 Android ARM64 and x86_64 wheels available from Chaquopy's upstream wheel index; bundled and import-probed |
| pillow >=11.0 | Native image extension | Pillow 13.0.0 cp313 Android ARM64 and x86_64 wheels available from Py Extra Wheels; bundled and import-probed |
| pycairo >=1.14,<2.0.0 | Native Cairo binding | No compatible Android ARM64 wheel verified; requires Android Cairo/Pixman build |
| pydub >=0.22.0 | Pure Python wrapper | Candidate as Python code, but audio workflow still depends on a usable FFmpeg/PyAV path |
| pygments >=2.17 | Pure Python | Candidate; resolve a universal wheel |
| rich >=12.0.0 | Pure Python | Candidate; resolve a universal wheel |
| scipy >=1.15.0 (Python 3.13) | Native numerical extension | SciPy 1.16.1 cp313 Android ARM64 and x86_64 wheels available from Chaquopy's upstream index; bundled and import-probed in CI flavor only, deferred from device APK until Manim backend integration |
| screeninfo >=0.7.0 | Platform-sensitive display enumeration | Desktop monitor discovery is not an Android window API; replace with Android display metrics where needed |
| skia-pathops >=0.9.0 | Native extension | No compatible cp313 Android ARM64 wheel verified |
| srt >=3.0.0 | Pure Python | Candidate; resolve a universal wheel |
| svgelements >=1.9.0 | Pure Python | Candidate; resolve a universal wheel |
| tqdm >=4.21.0 | Pure Python | Candidate; resolve a universal wheel |
| typing-extensions >=4.12.0 | Pure Python | Candidate; resolve a universal wheel |
| watchdog >=2.0.0 | Platform-specific file observer | Desktop observer backends are not required by the Android app; do not include without a defined use case |

### Wheel source and verification notes (2026-11-30)

- Chaquopy 17.2 supports Python 3.13, ARM64 and minSdk 24. Python 3.13 is 64-bit only and is a better baseline for Android 16 KB page-size compatibility.
- NumPy 2.3.2 cp313 Android ARM64/x86_64 and SciPy 1.16.1 cp313 Android ARM64/x86_64 were found in Chaquopy's pypi-upstream index. Pillow 13.0.0 cp313 Android ARM64/x86_64 was found in Py Extra Wheels. NumPy and Pillow are included in the ARM64 device flavor; SciPy is included only in the x86_64 CI flavor.
- The wheel indexes are third-party or upstream-preview sources. Pin exact versions, inspect provenance and native ELF dependencies, and run APK-level import tests before treating these wheels as production-ready.
- Android 16 KB support is not guaranteed by the Python version alone. Every native shared library, including transitive BLAS, Fortran, FreeType, JPEG and PNG libraries, must have compatible ELF alignment and load correctly.
- Chaquopy 17.x pip requirements are installed from binary wheels. Desktop manylinux_aarch64 or Termux linux_aarch64 wheels are not Android wheels.

Not verified means no compatible public wheel was confirmed in the inspected indexes; it does not prove no private or third-party build exists. A wheel filename is not sufficient evidence that all ELF dependencies load successfully inside the APK.

## ManimCE eager import closure

The upstream v0.22.1 package cannot be imported as a full Android module by adding Cairo/Pango alone. Its initializer eagerly imports modules which pull in additional dependencies:

- `manim/__init__.py` imports `mobject.geometry.boolean_ops`, which imports `pathops` from `skia-pathops`.
- `manim/__init__.py` imports `scene.scene_file_writer`, which imports PyAV (`av`) at module load time.
- `manim/__init__.py` imports `scene.scene`; that module imports `watchdog` and the OpenGL renderer, which imports `moderngl`.
- `manim/__init__.py` imports `mobject.text.text_mobject`, which imports `manimpango`.
- The scene writer also imports Pillow and SRT. The Cairo renderer needs Pycairo.

Upstream source references: [initializer](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/__init__.py), [scene writer](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/scene/scene_file_writer.py), [scene module](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/scene/scene.py), [OpenGL renderer](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/renderer/opengl_renderer.py), [boolean operations](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/mobject/geometry/boolean_ops.py), and [text mobject](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/mobject/text/text_mobject.py).

A restricted Cairo-only port therefore needs explicit lazy/optional imports, an Android-compatible output adapter, and a defined policy for boolean geometry and desktop file watching. Do not label that patched subset as unmodified full ManimCE.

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

## Native wheel build diagnosis (2026-11-30)

The first cibuildwheel Android attempt successfully produced the ARM64 Cairo/Pango static stack, but failed before cibuildwheel started. The source-distribution acquisition step used `pip download --no-binary=:all:`, which triggered Pycairo's PEP 517 metadata hook on the x86_64 GitHub runner. Meson therefore selected host `cc` and tried to link the Android AArch64 `libcairo.a`, producing an ELF machine mismatch (`EM: 183`). The fix is to download the pinned PyPI sdist archives directly, verify each archive against the SHA-256 digest in PyPI's JSON metadata, and only then pass the extracted source directories to cibuildwheel. The Android cross-build environment must own all PEP 517 metadata and compilation steps.

## Build and validation

The Android CI runner provides JDK 17, Android SDK 36, Gradle 8.13 and host Python 3.13. Host Python tests pass, including the no-SciPy fallback test; the ARM64 device variant builds and the x86_64 CI flavor passes embedded-runtime instrumentation tests. With SciPy included, the ARM64 debug APK measured 75,743,068 bytes. The device flavor without SciPy measures 41,084,588 bytes, a reduction of 34,658,480 bytes (45.8%). Inspection of the packaged requirements archive confirms that SciPy is absent from the device APK. Physical ARM64 device imports and 16 KB ELF inspection remain required before production enablement.

## Next milestones

1. Measure the reduced ARM64 device APK and verify the no-SciPy fallback path.
2. Complete the pinned Cairo/Pango cross-build, then cross-build Pycairo and ManimPango with cibuildwheel Android mode.
3. Audit AArch64 ELF dependencies and 16 KB PT_LOAD alignment before considering wheel integration.
4. Build the remaining Manim native dependencies and patch the import closure only after each package is validated.
5. Add Manim compatibility incrementally only after each dependency and scene is demonstrated on physical ARM64 devices.
