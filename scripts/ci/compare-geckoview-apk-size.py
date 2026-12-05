#!/usr/bin/env python3
"""Compare normal ExambroDX APKs with isolated GeckoView-injected APKs."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import zipfile


def inspect(path: Path, expected_abi: str) -> dict:
    if not path.is_file():
        raise SystemExit(f"APK missing: {path}")
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        native = sorted({
            name.split("/")[1]
            for name in names
            if name.startswith("lib/") and name.endswith(".so") and len(name.split("/")) >= 3
        })
        gecko_present = any(name.endswith("/libxul.so") for name in names)
    if native != [expected_abi]:
        raise SystemExit(f"{path}: expected only {expected_abi}, found {native}")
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
            inspect(args.baseline_device, "arm64-v8a"),
            inspect(args.probe_device, "arm64-v8a"),
        ),
        "ci_x86_64": (
            inspect(args.baseline_ci, "x86_64"),
            inspect(args.probe_ci, "x86_64"),
        ),
    }

    report = {"comparison": {}}
    for name, (baseline, probe) in pairs.items():
        if not probe["geckoview_libxul_present"]:
            raise SystemExit(f"{name}: GeckoView libxul.so missing; dependency was not packaged")
        delta = probe["bytes"] - baseline["bytes"]
        report["comparison"][name] = {
            "baseline": baseline,
            "with_geckoview": probe,
            "delta_bytes": delta,
            "delta_mib": round(delta / (1024 * 1024), 2),
            "delta_percent": round((delta / baseline["bytes"]) * 100, 2) if baseline["bytes"] else None,
        }

    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
