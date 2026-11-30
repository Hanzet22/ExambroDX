# ExambroDX Python Animation Runtime

## Scope

This change introduces an embedded Python 3.11 runtime and a narrow Kotlin-to-Python bridge. The selected Android ABI is `arm64-v8a`, matching the current product target and `minSdk 31`.

The first runtime milestone proves that Python is bundled in the APK, starts on demand, and returns a validated declarative animation plan to the Android host. The initial demo uses the Android-native renderer; ManimCE remains a separately gated backend.

## Architecture

- **Host:** Kotlin/Android owns lifecycle, UI, rendering, and output.
- **Runtime:** Chaquopy 17.2 embeds CPython 3.11 for ARM64.
- **Python API:** `app/src/main/python/exambrodx_animation.py` contains trusted, bundled animation-plan functions.
- **Bridge:** `PythonAnimationRuntime` initializes Python lazily and calls only named module functions. It does not expose `eval`, `exec`, arbitrary module imports, or a WebView bridge.
- **Native backend:** `AnimationPlanView` renders the bounded plan using Android Canvas and Android property animations.
- **Manim backend:** remains experimental until its native dependency stack is proven on Android ARM64.

## Why ManimCE is not installed yet

ManimCE is not a pure-Python dependency. Its current project metadata includes native-heavy packages such as PyAV (`av`), ManimPango, ModernGL, Pycairo, NumPy, SciPy, Pillow, and geometry extensions. A standard desktop Linux wheel is not an Android ARM64 wheel.

Chaquopy 17.x uses binary-only pip installation for package requirements. Therefore, a source distribution which has no compatible Android wheel cannot simply be compiled during the normal app pip-install step. Native packages must be supplied as Android-compatible wheels or built and packaged through a separately maintained Android native toolchain.

The dependency porting work must independently establish:
1. Android ARM64 ABI compatibility and 16 KB page-size compatibility where relevant.
2. Python 3.11 ABI compatibility.
3. All transitive shared-library dependencies and their load order.
4. Font discovery, text shaping, and offline font resource handling.
5. EGL/OpenGL context ownership and lifecycle.
6. Video encoding/muxing strategy and storage limits.

No claim is made that full ManimCE currently runs on Android.

## Runtime dependency audit

| Component | Purpose | Current disposition |
| --- | --- | --- |
| Chaquopy 17.2.0 | Embedded CPython and Kotlin bridge | Integrated |
| Python 3.11 | Runtime ABI | Configured |
| NumPy / SciPy | Numerical operations | Not added; verify Android wheels first |
| Pillow | Image operations | Not added; verify Android wheel and codecs |
| NetworkX | Graph algorithms | Pure Python candidate; add only when required |
| Pycairo / Cairo | Vector rendering | Native port required |
| ManimPango / Pango / HarfBuzz / GLib | Text shaping | Native port and fontconfig strategy required |
| ModernGL / EGL | OpenGL rendering | Android EGL integration required |
| PyAV / FFmpeg | Video I/O | Native Android build and licensing review required |
| skia-pathops / mapbox-earcut | Geometry helpers | Verify Android wheels and ABI before inclusion |

## Security boundaries

Python is an embedded interpreter, not a security sandbox. Only application-bundled and trusted Python modules may execute. Do not load scripts from WebView pages, remote URLs, exam content, user-selected documents, or downloaded files.

The bridge accepts a short title and returns a small JSON plan with an allowlisted operation set and bounded durations. It does not grant Python direct network access, arbitrary filesystem access, or access to WebView JavaScript.

Rendering runs on the Android UI animation system and must remain lightweight. More expensive scene generation must run off the UI thread, use app-private cache locations, enforce memory/time/output limits, and be cancelled with the owning Android lifecycle. These controls are resource and API boundaries, not a sandbox for hostile Python code.

## Build and validation

The Android CI runner must provide JDK 17, Android SDK 36, Gradle 8.13, and host Python 3.11. Python unit tests run separately from the Android build. Android CI remains a validation signal; a failure is a diagnosis input and does not by itself close the implementation work.

## Next milestones

1. Validate the embedded interpreter in an ARM64 debug APK and on a physical Android 12+ device.
2. Add instrumentation coverage for runtime startup and Python-to-Kotlin plan exchange.
3. Prototype native dependency builds independently, starting with the smallest required rendering subset.
4. Add Manim compatibility incrementally only after each native dependency is demonstrated on-device.
