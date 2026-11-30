#!/usr/bin/env python3
"""Audit Android ARM64 native wheels before they are considered for APK use."""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path


EXPECTED_SUFFIX = "-cp313-cp313-android_31_arm64_v8a.whl"
EXPECTED_PACKAGES = {"pycairo", "manimpango"}
SYSTEM_LIBRARIES = {
    "libandroid.so",
    "libatomic.so",
    "libc.so",
    "libc++_shared.so",
    "libdl.so",
    "libEGL.so",
    "libGLESv2.so",
    "libjnigraphics.so",
    "liblog.so",
    "libm.so",
    "libmediandk.so",
    "libnativewindow.so",
    "libOpenSLES.so",
    "libvulkan.so",
    "libz.so",
}


def run_readelf(readelf: Path, option: str, binary: Path) -> str:
    result = subprocess.run(
        [str(readelf), option, str(binary)],
        check=True,
        capture_output=True,
        text=True,
    )
    return result.stdout


def inspect_wheel(wheel: Path, readelf: Path, strict_16k: bool) -> dict:
    if not wheel.name.endswith(EXPECTED_SUFFIX):
        raise ValueError(f"Unexpected wheel ABI/API tag: {wheel.name}")

    digest = hashlib.sha256(wheel.read_bytes()).hexdigest()
    with zipfile.ZipFile(wheel) as archive, tempfile.TemporaryDirectory() as temp:
        names = archive.namelist()
        shared_objects = [name for name in names if name.endswith(".so")]
        if not shared_objects:
            raise ValueError(f"No native shared objects found in {wheel.name}")

        binaries = []
        for index, member in enumerate(shared_objects):
            binary = Path(temp) / f"{index}_{Path(member).name}"
            binary.write_bytes(archive.read(member))

            header = run_readelf(readelf, "-h", binary)
            machine = re.search(r"Machine:\s*(.+)", header)
            machine_name = machine.group(1).strip() if machine else "unknown"
            if machine_name != "AArch64":
                raise ValueError(
                    f"{wheel.name}:{member} has unexpected ELF machine {machine_name}"
                )

            program_headers = run_readelf(readelf, "-lW", binary)
            load_alignments = [
                int(value, 16)
                for value in re.findall(
                    r"^\s*LOAD\s+.*?\s+(0x[0-9a-fA-F]+)\s*$",
                    program_headers,
                    re.MULTILINE,
                )
            ]
            if not load_alignments:
                raise ValueError(f"No PT_LOAD segments found in {member}")
            compatible_16k = all(value >= 0x4000 for value in load_alignments)
            if strict_16k and not compatible_16k:
                raise ValueError(
                    f"{wheel.name}:{member} is not 16 KB page aligned: "
                    f"{[hex(value) for value in load_alignments]}"
                )

            dynamic = run_readelf(readelf, "-dW", binary)
            needed = sorted(set(re.findall(r"Shared library: \[(.+?)\]", dynamic)))
            unresolved_candidates = sorted(set(needed) - SYSTEM_LIBRARIES)
            binaries.append(
                {
                    "member": member,
                    "machine": machine_name,
                    "load_alignments": [hex(value) for value in load_alignments],
                    "page_size_16k_compatible": compatible_16k,
                    "needed_libraries": needed,
                    "non_system_needed_libraries": unresolved_candidates,
                }
            )

        wheel_metadata = [
            name for name in names
            if name.endswith(".dist-info/WHEEL")
        ]
        license_files = [
            name for name in names
            if any(token in name.lower() for token in
                   ("license", "licence", "copying", "notice", "copyright"))
        ]
        if not wheel_metadata:
            raise ValueError(f"Missing WHEEL metadata in {wheel.name}")

        return {
            "wheel": wheel.name,
            "sha256": digest,
            "native_objects": binaries,
            "license_files": license_files,
        }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--wheelhouse", type=Path, required=True)
    parser.add_argument("--readelf", type=Path, required=True)
    parser.add_argument("--report", type=Path, default=Path("native-wheel-audit.json"))
    parser.add_argument("--strict-16k", action="store_true")
    args = parser.parse_args()

    if not args.readelf.is_file():
        parser.error(f"llvm-readelf not found: {args.readelf}")

    wheels = sorted(args.wheelhouse.glob("*.whl"))
    packages = {wheel.name.split("-", 1)[0].lower().replace("_", "-") for wheel in wheels}
    if not EXPECTED_PACKAGES.issubset(packages):
        missing = sorted(EXPECTED_PACKAGES - packages)
        print(f"Missing expected native wheels: {', '.join(missing)}", file=sys.stderr)
        return 1

    results = []
    errors = []
    for wheel in wheels:
        try:
            results.append(inspect_wheel(wheel, args.readelf, args.strict_16k))
        except (OSError, ValueError, zipfile.BadZipFile, subprocess.CalledProcessError) as error:
            errors.append(f"{wheel.name}: {error}")

    report = {
        "target": "Android arm64-v8a, API 31, CPython 3.13",
        "strict_16k": args.strict_16k,
        "wheels": results,
        "errors": errors,
        "passed": not errors and len(results) >= len(EXPECTED_PACKAGES),
    }
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
