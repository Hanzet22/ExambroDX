#!/usr/bin/env bash
set -euo pipefail

: "${VCPKG_INSTALL_ROOT:?VCPKG_INSTALL_ROOT must point to the vcpkg install root}"
: "${ANDROID_HOME:?ANDROID_HOME must point to the Android SDK}"
: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to the Android NDK}"

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
PREFIX="$VCPKG_INSTALL_ROOT/arm64-android-exambro"
WORK="$ROOT/build/manim-native"
SDISTS="$WORK/sdists"
SOURCES="$WORK/sources"
WHEELS="$WORK/wheelhouse"

# Add the vcpkg target .pc files without replacing cibuildwheel's Android
# cross-Python pkg-config directory.
export PKG_CONFIG_PATH="$PREFIX/lib/pkgconfig:$PREFIX/share/pkgconfig"
export ANDROID_API_LEVEL=31
export CIBW_BUILD="cp313-android_arm64_v8a"
export CIBW_BUILD_FRONTEND=build
export CIBW_TEST_SKIP="*"
export CIBW_BUILD_VERBOSITY=1
export CIBW_ENVIRONMENT="PKG_CONFIG_PATH=$PKG_CONFIG_PATH"

# cibuildwheel 3.1.3 prepares its Android Python prefix under /tmp, but its
# before_build hook runs before Android's PKG_CONFIG_LIBDIR exports are applied.
# Resolve that generated prefix explicitly so the patch and pkg-config checks
# operate on the target Python metadata, not the host Python installation.
export CIBW_BEFORE_BUILD="export PKG_CONFIG_LIBDIR=\"\$(find /tmp -type d -path '*/cp313-android_arm64_v8a/python/prefix/lib/pkgconfig' -print -quit)\" && test -n \"\$PKG_CONFIG_LIBDIR\" && python \"$ROOT/scripts/manim_android/patch-python-pkgconfig.py\" && pkg-config --modversion cairo pangocairo pangofc && pkg-config --cflags pangocairo pangofc && pkg-config --cflags pangocairo pangofc && pkg-config --libs python-3.13"

mkdir -p "$SDISTS" "$SOURCES" "$WHEELS"
# Download pinned source archives directly from PyPI. "pip download" may run
# PEP 517 metadata hooks on the host before cibuildwheel creates its Android
# cross-build environment; Pycairo's Meson metadata step then sees host cc and
# incorrectly attempts to link the Android AArch64 static Cairo archive.
download_sdist() {
  local package="$1"
  local version="$2"
  python - "$package" "$version" "$SDISTS" <<'PY'
import hashlib
import json
import sys
import urllib.request
from pathlib import Path

package, version, destination = sys.argv[1:]
api_url = f"https://pypi.org/pypi/{package}/{version}/json"
request = urllib.request.Request(api_url, headers={"User-Agent": "ExambroDX-Android-Wheel-Builder/1.0"})
with urllib.request.urlopen(request, timeout=60) as response:
    metadata = json.load(response)

sdists = [item for item in metadata["urls"] if item["packagetype"] == "sdist"]
if len(sdists) != 1:
    raise SystemExit(f"Expected one sdist for {package}=={version}, found {len(sdists)}")

artifact = sdists[0]
url = artifact["url"]
if not url.startswith("https://files.pythonhosted.org/"):
    raise SystemExit(f"Unexpected PyPI artifact host: {url}")

with urllib.request.urlopen(url, timeout=120) as response:
    content = response.read()

actual = hashlib.sha256(content).hexdigest()
expected = artifact["digests"]["sha256"]
if actual != expected:
    raise SystemExit(f"SHA256 mismatch for {artifact['filename']}: {actual} != {expected}")

path = Path(destination) / artifact["filename"]
path.write_bytes(content)
print(f"Downloaded {path.name} (sha256={actual})")
PY
}

download_sdist "pycairo" "1.29.0"
download_sdist "manimpango" "0.7.1"

for archive in "$SDISTS"/*.tar.gz; do
  name="$(basename "$archive" .tar.gz)"
  destination="$SOURCES/$name"
  mkdir -p "$destination"
  tar -xzf "$archive" -C "$destination" --strip-components=1
done


# ManimPango 0.7.1 treats PKG_CONFIG as one executable token, but CPython's
# Android cross-build exports "pkg-config --define-prefix". Patch the pinned
# sdist to split that command safely so its --cflags/--libs queries reach pkg-config.
manimpango_source="$(find "$SOURCES" -mindepth 1 -maxdepth 1 -type d -iname 'manimpango-*' -print -quit)"
if [[ -z "$manimpango_source" ]]; then
  echo "Could not find extracted ManimPango source directory" >&2
  exit 1
fi
python "$ROOT/scripts/manim_android/patch-manimpango-pkg-config.py" "$manimpango_source"

for package in pycairo manimpango; do
  source_dir="$(find "$SOURCES" -mindepth 1 -maxdepth 1 -type d -iname "$package-*" -print -quit)"
  if [[ -z "$source_dir" ]]; then
    echo "Could not find source directory for $package" >&2
    exit 1
  fi
  if [[ "$package" == "manimpango" ]]; then
    python "$ROOT/scripts/manim_android/patch-manimpango-pkg-config.py" "$source_dir"
  fi
  echo "Building Android wheel: $package from $source_dir"
  python -m cibuildwheel --platform android --archs arm64_v8a "$source_dir" --output-dir "$WHEELS"
done

echo "Built wheels:"
find "$WHEELS" -maxdepth 1 -type f -name '*.whl' -print
