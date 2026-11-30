#!/usr/bin/env bash
set -euo pipefail

: "${VCPKG_ROOT:?VCPKG_ROOT must point to the pinned vcpkg checkout}"
: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to the Android NDK}"

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
INSTALL_ROOT="${VCPKG_INSTALL_ROOT:-$ROOT/build/manim-native/installed}"
TRIPLET="arm64-android-exambro"

"$VCPKG_ROOT/vcpkg" install \
  --triplet "$TRIPLET" \
  --host-triplet x64-linux \
  --overlay-triplets "$ROOT/scripts/manim_android/triplets" \
  --x-manifest-root "$ROOT/scripts/manim_android" \
  --x-install-root "$INSTALL_ROOT"

PREFIX="$INSTALL_ROOT/$TRIPLET"
export PKG_CONFIG_LIBDIR="$PREFIX/lib/pkgconfig:$PREFIX/share/pkgconfig"
export PKG_CONFIG_PATH=""

echo "Native prefix: $PREFIX"
echo "Cairo: $(pkg-config --modversion cairo)"
echo "PangoCairo: $(pkg-config --modversion pangocairo)"
echo "Static PangoCairo link flags:"
pkg-config --static --libs pangocairo

mkdir -p "$ROOT/build/manim-native"
tar -C "$PREFIX" -czf "$ROOT/build/manim-native/pango-cairo-arm64-api31.tar.gz" \
  include lib share licenses

echo "Native stack archive created."
