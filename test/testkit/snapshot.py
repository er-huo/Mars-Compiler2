from __future__ import annotations

import difflib
from pathlib import Path


def normalize_text(text: str) -> str:
    return text.replace("\r\n", "\n")


def write_text(path: Path, content: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(normalize_text(content), encoding="utf-8", newline="\n")


def read_text(path: Path) -> str:
    return normalize_text(path.read_text(encoding="utf-8"))


def compare_text(expected: str, actual: str) -> bool:
    return normalize_text(expected) == normalize_text(actual)


def build_diff(expected: str, actual: str, expected_label: str, actual_label: str) -> str:
    return "".join(
        difflib.unified_diff(
            normalize_text(expected).splitlines(keepends=True),
            normalize_text(actual).splitlines(keepends=True),
            fromfile=expected_label,
            tofile=actual_label,
        )
    )


def bless_file(actual_path: Path, expected_path: Path) -> None:
    write_text(expected_path, read_text(actual_path))
