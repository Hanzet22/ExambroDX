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
4. Inspect each wheel and every native ELF dependency before adding it to the APK.
5. Add the wheel files to Chaquopy through a pinned local wheelhouse. Do not point the app build at a moving third-party index for these custom native packages.

## Important limitations

- cibuildwheel's ARM64 wheel build on an x86_64 runner does not execute ARM64 device tests. This workflow is a cross-build, not a device validation.
- No ManimCE package is enabled by this toolchain alone. PyAV/FFmpeg, ModernGL/glcontext, mapbox-earcut, skia-pathops and audioop-lts remain separate tasks.
- Manim's initializer and scene writer eagerly import modules beyond the Cairo/Pango pair. A restricted Cairo-only Manim package requires a small, documented patch to the pinned Manim source and import tests. It must not be represented as unmodified full ManimCE.
- vcpkg output is statically linked into the Python extension wheels where possible. Review LGPL/MPL notices and preserve the complete third-party license inventory from the vcpkg `share/<port>/copyright` files. The native archive includes the `share` directory.
- The generated native libraries and wheels are build artifacts. They are not committed to the repository.
