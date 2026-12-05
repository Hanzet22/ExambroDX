#!/usr/bin/env python3
"""Compare normal ExambroDX APKs with isolated GeckoView-injected APKs."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import zipfile


def inspect(path: Path, expected_abi: str, *, require_native: bool) -> dict:
    if not path.is_file():
        raise SystemExit(f"APK missing: {path}")
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        native = sorted({
            parts[1]
            for name in names
            if name.endswith(".so")
            for parts in [name.split("/")]
            if len(parts) >= 3 and parts[0] == "lib"
        })
        gecko_present = any(
            name.startswith(f"lib/{expected_abi}/") and name.endswith("/libxul.so")
            for name in names
        )

    # The current baseline app may contain no JNI libraries at all. That is a
    # valid baseline; if it does package native code, it must match the flavor.
    # The GeckoView probe must package native code for exactly the requested ABI.
    allowed = [expected_abi] if require_native else []
    if require_native:
        if native != [expected_abi]:
            raise SystemExit(f"{path}: expected only {expected_abi}, found {native}")
    elif native not in ([], allowed):
        raise SystemExit(
            f"{path}: baseline may contain no native libraries or only "
            f"{expected_abi}; found {native}"
        )

    return {
        "file": path.name,
        "bytes": path.stat().st_size,
        "mib": round(path.stat().st_size / (1024 * 1024), 2),
        "native_abis": native,
        "geckoview_libxul_present": gecko_present,
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--baseline-device", type=Path, required=True)
    parser.add_argument("--probe-device", type=Path, required=True)
    parser.add_argument("--baseline-ci", type=Path, required=True)
    parser.add_argument("--probe-ci", type=Path, required=True)
    parser.add_argument("--report", type=Path, required=True)
    args = parser.parse_args()

    pairs = {
        "device_arm64": (
            inspect(args.baseline_device, "arm64-v8a", require_native=False),
            inspect(args.probe_device, "arm64-v8a", require_native=True),
        ),
        "ci_x86_64": (
            inspect(args.baseline_ci, "x86_64", require_native=False),
            inspect(args.probe_ci, "x86_64", require_native=True),
        ),
    }

    report = {"comparison": {}}
    for name, (baseline, probe) in pairs.items():
        if not probe["geckoview_libxul_present"]:
            raise SystemExit(
                f"{name}: GeckoView libxul.so missing for the expected ABI; "
                "dependency was not packaged correctly"
            )
        delta = probe["bytes"] - baseline["bytes"]
        report["comparison"][name] = {
            "baseline": baseline,
            "with_geckoview": probe,
            "delta_bytes": delta,
            "delta_mib": round(delta / (1024 * 1024), 2),
            "delta_percent": round((delta / baseline["bytes"]) * 100, 2)
            if baseline["bytes"] else None,
        }

    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
