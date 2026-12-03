#!/usr/bin/env python3
"""Extract one version section from CHANGELOG.md for a GitHub Release."""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CHANGELOG = ROOT / "CHANGELOG.md"


def version_from_properties() -> str:
    for line in (ROOT / "app" / "version.properties").read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("VERSION_NAME="):
            return line.split("=", 1)[1].strip()
    raise SystemExit("VERSION_NAME is missing in app/version.properties")


def extract(version: str) -> str:
    text = CHANGELOG.read_text(encoding="utf-8")
    heading = re.compile(
        rf"^##\s*\[?v?{re.escape(version)}\]?(?:\s*[-–—].*)?\s*$",
        re.MULTILINE,
    )
    match = heading.search(text)
    if match is None:
        raise SystemExit(f"CHANGELOG.md has no section for {version}")
    start = match.end()
    next_heading = re.search(r"^##\s", text[start:], re.MULTILINE)
    end = start + next_heading.start() if next_heading else len(text)
    section = text[start:end].strip()
    if not section:
        raise SystemExit(f"CHANGELOG.md section for {version} is empty")
    return section


def main() -> None:
    version = sys.argv[1] if len(sys.argv) > 1 else version_from_properties()
    print(extract(version))


if __name__ == "__main__":
    main()
