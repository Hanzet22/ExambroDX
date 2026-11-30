#!/usr/bin/env python3
"""Normalize Android cross-Python pkg-config metadata for Meson builds.

Some Android Python cross-build prefixes ship python-<major>.<minor>.pc with
an unexpanded Makefile variable ($(BLDLIBRARY)) in Libs. pkg-config passes
that token through literally, and Clang then treats it as an input filename.
Replace only that exact token with the matching versioned Python library.
"""
from __future__ import annotations

import os
import re
import sys
from pathlib import Path


def main() -> int:
    search_path = os.environ.get("PKG_CONFIG_LIBDIR", "")
    if not search_path:
        print("PKG_CONFIG_LIBDIR is empty; cannot locate Android Python .pc files", file=sys.stderr)
        return 2

    changed: list[Path] = []
    for directory in filter(None, search_path.split(os.pathsep)):
        root = Path(directory)
        if not root.is_dir():
            continue
        for path in sorted(root.glob("python-*.pc")):
            if path.is_symlink():
                continue
            match = re.fullmatch(r"python-(\d+\.\d+)(?:-[^/]*)?\.pc", path.name)
            if not match:
                continue
            original = path.read_text(encoding="utf-8")
            if "$(BLDLIBRARY)" not in original:
                continue
            library_flag = f"-lpython{match.group(1)}"
            updated = original.replace("$(BLDLIBRARY)", library_flag)
            path.write_text(updated, encoding="utf-8")
            changed.append(path)
            print(f"Patched {path}: $(BLDLIBRARY) -> {library_flag}")

    if not changed:
        print(
            "No Android Python pkg-config file containing $(BLDLIBRARY) was found "
            f"under PKG_CONFIG_LIBDIR={search_path!r}",
            file=sys.stderr,
        )
        return 1

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
