#!/usr/bin/env python3
"""Patch ManimPango 0.7.1 to parse cibuildwheel's multi-token PKG_CONFIG."""

from pathlib import Path
import sys

setup_py = Path(sys.argv[1]) / "setup.py"
source = setup_py.read_text(encoding="utf-8")

replacements = [
    (
        'self.pkg_config = os.environ.get("PKG_CONFIG", "pkg-config")',
        'self.pkg_config = shlex.split(os.environ.get("PKG_CONFIG", "pkg-config"))',
        1,
    ),
    (
        'check_call([self.pkg_config, "--version"], stdout=subprocess.DEVNULL)',
        'check_call(self.pkg_config + ["--version"], stdout=subprocess.DEVNULL)',
        1,
    ),
    (
        '''        command = [
            self.pkg_config,
            "--print-errors",
            "--atleast-version",
            version,
            self.name,
        ]''',
        '''        command = self.pkg_config + [
            "--print-errors",
            "--atleast-version",
            version,
            self.name,
        ]''',
        1,
    ),
    (
        'Popen(\n                    [command, "--libs", name],',
        'Popen(\n                    command + ["--libs", name],',
        1,
    ),
    (
        'Popen(\n                    [command, "--cflags", name],',
        'Popen(\n                    command + ["--cflags", name],',
        1,
    ),
]

for old, new, expected_count in replacements:
    actual_count = source.count(old)
    if actual_count != expected_count:
        raise SystemExit(
            f"Unexpected ManimPango setup.py layout for {old!r}: "
            f"expected {expected_count}, found {actual_count}"
        )
    source = source.replace(old, new, expected_count)

setup_py.write_text(source, encoding="utf-8")
print(f"Patched {setup_py}: PKG_CONFIG is parsed as an argument vector")
