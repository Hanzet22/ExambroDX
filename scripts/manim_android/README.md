# ManimCE Android native dependency toolchain

This folder contains a reproducible first-stage Android ARM64 native build for the ManimCE Cairo/text stack.

## Target

- Android ABI: arm64-v8a
- Android API floor: 31
- CPython wheel ABI: cp313
- NDK: r29 (29.0.14206865)
- vcpkg baseline: ba33ef1a2fb3c6519e819cd767bb8fd1677f1323
- Native dependencies: Pango, Cairo, Pixman, GLib, HarfBuzz, FriBidi, Fontconfig, FreeType and their vcpkg-resolved dependencies. Host tools are built for x64-linux and require the Ubuntu packages `autoconf`, `autoconf-archive`, `automake`, and `libtool`.

## Build order

1. Run build-native-stack.sh to cross-compile the static native dependency prefix.
2. Confirm cairo and pangocairo pkg-config metadata resolves only inside the target prefix.
3. Run build-python-wheels.sh to cross-build Pycairo 1.29.0 and ManimPango 0.7.1 as cp313 Android ARM64 wheels.
4. Run `audit-native-wheels.py` to verify CPython/API/ABI tags, AArch64 ELF machine type, PT_LOAD alignment for 16 KB page devices, DT_NEEDED entries, hashes and bundled license files.
5. Review the JSON audit report and every non-system ELF dependency before adding any wheel to the APK.
6. Add the wheel files to Chaquopy through a pinned local wheelhouse. Do not point the app build at a moving third-party index for these custom native packages.

## ManimPango Android pkg-config compatibility patch

cibuildwheel 3.1.3 derives Android cross-build variables from CPython's
`Android/android-env.sh`, which exports `PKG_CONFIG="pkg-config --define-prefix"`.
ManimPango 0.7.1 treats that entire value as one executable token in its
subprocess calls instead of splitting it into the executable and arguments.
Its setup script therefore cannot reliably query Pango/Cairo flags, leaving
the extension compiler without the Cairo include directory.

Before the ManimPango wheel build, `patch-manimpango-pkg-config.py` applies a
strict source patch using the `shlex` module already imported upstream. It
splits `PKG_CONFIG` for the version check, minimum-version check, linker flags,
and compiler flags. The patch fails closed if the pinned upstream source
layout changes. It modifies only the downloaded build workspace; no
third-party source or wheel is committed.

The preflight prints `pkg-config --cflags pangocairo pangofc` so missing
target include paths are visible before compilation.

## ManimCE 0.22.1 import-closure audit

The upstream package is not a drop-in Android module even after the Cairo/Pango wheels exist. The pinned source has eager imports which pull in other native and desktop-oriented dependencies:

- `manim/__init__.py` imports `mobject.geometry.boolean_ops`, which imports `pathops` (the `skia-pathops` distribution).
- `manim/__init__.py` imports `scene.scene_file_writer`, which imports `av` (PyAV) at module import time.
- `manim/__init__.py` imports `scene.scene`; that module imports `watchdog` and `renderer.opengl_renderer`, whose module imports `moderngl`.
- `manim/__init__.py` imports `mobject.text.text_mobject`, which imports `manimpango`.
- The scene writer also uses Pillow and SRT, while the Cairo renderer uses the Cairo/Pango stack.

Upstream references: [Manim initializer](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/__init__.py), [scene writer](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/scene/scene_file_writer.py), [scene module](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/scene/scene.py), [OpenGL renderer](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/renderer/opengl_renderer.py), [boolean operations](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/mobject/geometry/boolean_ops.py), and [text mobject](https://github.com/ManimCommunity/manim/blob/v0.22.1/manim/mobject/text/text_mobject.py).

Therefore, Pycairo and ManimPango alone do not make `import manim` work. A Cairo-only Android subset requires a documented source patch: make OpenGL and desktop file-watching imports optional, provide a no-video or Android MediaCodec-backed output adapter, and either port or explicitly remove the boolean-geometry and other unsupported modules. Such a build must be labelled a restricted Android Manim subset, not unmodified full ManimCE.

## Important limitations

- cibuildwheel's ARM64 wheel build on an x86_64 runner does not execute ARM64 device tests. This workflow is a cross-build, not a device validation.
- No ManimCE package is enabled by this toolchain alone. PyAV/FFmpeg, ModernGL/glcontext, mapbox-earcut, skia-pathops and audioop-lts remain separate tasks.
- Manim's initializer and scene writer eagerly import modules beyond the Cairo/Pango pair. A restricted Cairo-only Manim package requires a small, documented patch to the pinned Manim source and import tests. It must not be represented as unmodified full ManimCE.
- vcpkg output is statically linked into the Python extension wheels where possible. Review LGPL/MPL notices and preserve the complete third-party license inventory from the vcpkg `share/<port>/copyright` files. The native archive includes the `share` directory.
- The generated native libraries and wheels are build artifacts. They are not committed to the repository.
