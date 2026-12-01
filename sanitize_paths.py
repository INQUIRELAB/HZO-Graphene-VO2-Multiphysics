#!/usr/bin/env python3
"""
sanitize_paths.py
=================
Strips machine-specific absolute paths from text/code files in the repository,
replacing them with portable relative paths from the repository root.

Usage:
  python sanitize_paths.py [--dry-run]
"""

import os
import re
import sys

EXTENSIONS = {".java", ".py", ".json", ".md", ".txt", ".ps1", ".sh"}
DRY_RUN = "--dry-run" in sys.argv

# Order matters: longest/most-specific patterns first.
REPLACEMENTS = [
    # Markdown file:/// links -> relative ./ links
    (re.compile(r"file:///[cC]:/research/VO2_MIT_Cadence/Non-Volatile-Ferroelectric-VO2-Research/"), "./"),
    (re.compile(r"file:///[cC]:\\research\\VO2_MIT_Cadence\\Non-Volatile-Ferroelectric-VO2-Research\\"), "./"),
    # Escaped Windows paths in strings -> relative path from repo root
    (re.compile(r"[cC]:\\\\research\\\\VO2_MIT_Cadence\\\\Non-Volatile-Ferroelectric-VO2-Research\\\\"), ""),
    (re.compile(r"[cC]:\\\\research\\\\VO2_MIT_Cadence\\\\Non-Volatile-Ferroelectric-VO2-Research"), "."),
    # Forward-slash and single-backslash repo root with trailing slash -> relative path
    (re.compile(r"[cC]:[/\\]research[/\\]VO2_MIT_Cadence[/\\]Non-Volatile-Ferroelectric-VO2-Research[/\\]"), ""),
    # Bare repo root without trailing slash -> "."
    (re.compile(r"[cC]:[/\\]research[/\\]VO2_MIT_Cadence[/\\]Non-Volatile-Ferroelectric-VO2-Research"), "."),
    # Local Python executable path -> portable "python"
    (re.compile(r"[cC]:[/\\]research[/\\]VO2_MIT_Cadence[/\\]py311[/\\]python\.exe"), "python"),
    # User-specific scratch/artifact/downloads paths
    (re.compile(r"[cC]:[/\\]+Users[/\\]+MiGo-PC[/\\]+\.gemini[/\\]+antigravity[/\\]+brain[/\\]+[0-9a-f-]+[/\\]+scratch[/\\]+"), "manuscript_data/06_reviewer_weaknesses_resolved/"),
    (re.compile(r"[cC]:[/\\]+Users[/\\]+MiGo-PC[/\\]+\.gemini[/\\]+antigravity[/\\]+brain[/\\]+[0-9a-f-]+"), "manuscript_data"),
    (re.compile(r"[cC]:[/\\]+Users[/\\]+MiGo-PC[/\\]+Downloads[/\\]+"), ""),
    (re.compile(r"[cC]:[/\\]+Users[/\\]+MiGo-PC"), "."),
]


def sanitize_file(path: str) -> bool:
    with open(path, "r", encoding="utf-8", errors="replace") as fh:
        original = fh.read()

    text = original
    for pattern, repl in REPLACEMENTS:
        text = pattern.sub(repl, text)

    if text == original:
        return False

    if not DRY_RUN:
        with open(path, "w", encoding="utf-8") as fh:
            fh.write(text)
    return True


def main():
    repo_root = os.path.dirname(os.path.abspath(__file__))
    changed = []

    for dirpath, dirnames, filenames in os.walk(repo_root):
        dirnames[:] = [d for d in dirnames if not d.startswith(".") and d != "__pycache__"]
        for fname in filenames:
            ext = os.path.splitext(fname)[1].lower()
            if ext not in EXTENSIONS:
                continue
            full = os.path.join(dirpath, fname)
            if os.path.abspath(full) == os.path.abspath(__file__):
                continue
            if sanitize_file(full):
                rel = os.path.relpath(full, repo_root)
                changed.append(rel)

    print(f"{'Would modify' if DRY_RUN else 'Modified'} {len(changed)} file(s).")
    for rel in changed[:20]:
        print(f"  - {rel}")
    if len(changed) > 20:
        print(f"  ... and {len(changed) - 20} more.")


if __name__ == "__main__":
    main()
