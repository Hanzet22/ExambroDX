#!/usr/bin/env bash
set -euo pipefail

: "${VCPKG_INSTALL_ROOT:?VCPKG_INSTALL_ROOT must point to the vcpkg install root}"
: "${ANDROID_HOME:?ANDROID_HOME must point to the Android SDK}"
: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to the Android NDK}"

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
PREFIX="$VCPKG_INSTALL_ROOT/arm64-android-exambro"
WORK="$ROOT/build/manim-native"
SDISTS="$WORK/sdists"
SOURCES="$WORK/sources"
WHEELS="$WORK/wheelhouse"

export PKG_CONFIG_LIBDIR="$PREFIX/lib/pkgconfig:$PREFIX/share/pkgconfig"
export PKG_CONFIG_PATH=""
export ANDROID_API_LEVEL=31
export CIBW_PLATFORM=android
export CIBW_BUILD="cp313-android_arm64_v8a"
export CIBW_ARCHS=arm64_v8a
export CIBW_BUILD_FRONTEND=build
export CIBW_TEST_SKIP="*"
export CIBW_BUILD_VERBOSITY=1
export CIBW_ENVIRONMENT="PKG_CONFIG_LIBDIR=$PKG_CONFIG_LIBDIR PKG_CONFIG_PATH=''"

mkdir -p "$SDISTS" "$SOURCES" "$WHEELS"
python -m pip download --no-deps --no-binary=:all: --dest "$SDISTS" \
  "pycairo==1.29.0" "manimpango==0.7.1"

for archive in "$SDISTS"/*.tar.gz; do
  name="$(basename "$archive" .tar.gz)"
  destination="$SOURCES/$name"
  mkdir -p "$destination"
  tar -xzf "$archive" -C "$destination" --strip-components=1
done

for package in pycairo manimpango; do
  source_dir="$(find "$SOURCES" -mindepth 1 -maxdepth 1 -type d -iname "$package-*" -print -quit)"
  if [[ -z "$source_dir" ]]; then
    echo "Could not find source directory for $package" >&2
    exit 1
  fi
  echo "Building Android wheel: $package from $source_dir"
  python -m cibuildwheel "$source_dir" --output-dir "$WHEELS"
done

echo "Built wheels:"
find "$WHEELS" -maxdepth 1 -type f -name '*.whl' -print
