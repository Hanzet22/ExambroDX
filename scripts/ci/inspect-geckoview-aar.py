#!/usr/bin/env python3
"""Inspect a pinned GeckoView AAR without adding it to the application classpath."""
from __future__ import annotations

import argparse
import json
import sys
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"


def inspect_aar(path: Path) -> dict:
    if not path.is_file():
        raise SystemExit(f"AAR not found: {path}")

    with zipfile.ZipFile(path) as archive:
        bad_member = archive.testzip()
        if bad_member:
            raise SystemExit(f"Corrupt AAR member: {bad_member}")

        names = archive.namelist()
        if "AndroidManifest.xml" not in names:
            raise SystemExit("AAR has no AndroidManifest.xml")

        manifest_bytes = archive.read("AndroidManifest.xml")
        try:
            root = ET.fromstring(manifest_bytes)
        except ET.ParseError as error:
            raise SystemExit(
                "AAR manifest is not plain XML; inspect it with Android aapt2 before "
                f"accepting this artifact. Parser detail: {error}"
            )

        uses_sdk = root.find("uses-sdk")
        min_sdk_raw = uses_sdk.get(ANDROID_NS + "minSdkVersion") if uses_sdk is not None else None
        try:
            min_sdk = int(min_sdk_raw) if min_sdk_raw is not None else None
        except ValueError:
            min_sdk = None

        permissions = sorted({
            element.get(ANDROID_NS + "name", "")
            for element in root
            if element.tag in {"uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m"}
        } - {""})

        abi_files: dict[str, list[str]] = {}
        for name in names:
            if name.startswith("jni/") and name.endswith(".so"):
                parts = name.split("/")
                if len(parts) >= 3:
                    abi_files.setdefault(parts[1], []).append(name)

        native_count = sum(len(files) for files in abi_files.values())
        native_uncompressed = sum(archive.getinfo(name).file_size for files in abi_files.values() for name in files)
        assets_native = [
            name for name in names
            if name.startswith("assets/") and name.endswith((".so", ".so.xz", ".bin"))
        ]

    return {
        "aar": path.name,
        "aar_bytes": path.stat().st_size,
        "aar_mib": round(path.stat().st_size / (1024 * 1024), 2),
        "manifest_min_sdk": min_sdk,
        "manifest_min_sdk_raw": min_sdk_raw,
        "manifest_permissions": permissions,
        "jni_abis": sorted(abi_files),
        "jni_library_count": native_count,
        "jni_uncompressed_bytes": native_uncompressed,
        "native_asset_candidates": assets_native[:50],
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("aar", type=Path)
    parser.add_argument("--report", type=Path, default=Path("geckoview-aar-report.json"))
    parser.add_argument("--required-abis", default="arm64-v8a,x86_64")
    parser.add_argument("--min-sdk-ceiling", type=int, default=29)
    parser.add_argument("--max-aar-mib", type=float, default=300.0)
    args = parser.parse_args()

    report = inspect_aar(args.aar)
    required_abis = sorted({item.strip() for item in args.required_abis.split(",") if item.strip()})
    report["required_abis"] = required_abis
    report["min_sdk_ceiling"] = args.min_sdk_ceiling
    report["max_aar_mib"] = args.max_aar_mib

    failures = []
    if report["manifest_min_sdk"] is None:
        failures.append("AAR manifest minSdkVersion is absent or not a numeric value")
    elif report["manifest_min_sdk"] > args.min_sdk_ceiling:
        failures.append(
            f"AAR minSdkVersion {report['manifest_min_sdk']} exceeds app minSdk {args.min_sdk_ceiling}"
        )

    missing_abis = sorted(set(required_abis) - set(report["jni_abis"]))
    if missing_abis:
        failures.append(f"Missing required native ABI payloads: {', '.join(missing_abis)}")

    if report["aar_mib"] > args.max_aar_mib:
        failures.append(
            f"AAR size {report['aar_mib']} MiB exceeds the preflight ceiling {args.max_aar_mib} MiB"
        )

    report["result"] = "FAIL" if failures else "PASS"
    report["failures"] = failures
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))

    if failures:
        print("GeckoView artifact preflight failed:", file=sys.stderr)
        for failure in failures:
            print(f"- {failure}", file=sys.stderr)
        return 1

    print("GeckoView AAR passed artifact-only preflight; APK integration and security parity remain unverified.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
