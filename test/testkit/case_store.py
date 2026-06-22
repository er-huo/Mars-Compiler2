from __future__ import annotations

from dataclasses import dataclass
import json
import re
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[2]
TEST_ROOT = REPO_ROOT / "test"
CASES_ROOT = TEST_ROOT / "cases"
MANUAL_CASES_ROOT = CASES_ROOT / "manual"
GENERATED_CASES_ROOT = CASES_ROOT / "generated"
ARTIFACTS_ROOT = TEST_ROOT / "artifacts" / "latest"

_GENERATED_CASE_RE = re.compile(r"gen_(\d{6})$")


@dataclass(frozen=True)
class CasePaths:
    case_id: str
    kind: str
    root: Path
    input_path: Path
    meta_path: Path
    expect_dir: Path

    def read_meta(self) -> dict[str, Any]:
        return json.loads(self.meta_path.read_text(encoding="utf-8"))

    def relative_root(self) -> str:
        return self.root.relative_to(REPO_ROOT).as_posix()


def resolve_repo_path(path: str | Path) -> Path:
    raw = Path(path)
    return raw.resolve() if raw.is_absolute() else (REPO_ROOT / raw).resolve()


def load_case(path: str | Path) -> CasePaths:
    case_root = resolve_repo_path(path)
    if not case_root.exists():
        raise FileNotFoundError(f"case path does not exist: {case_root}")

    input_path = case_root / "input.sy"
    meta_path = case_root / "meta.json"
    expect_dir = case_root / "expect"
    if not input_path.exists():
        raise FileNotFoundError(f"missing case input: {input_path}")
    if not meta_path.exists():
        raise FileNotFoundError(f"missing case metadata: {meta_path}")

    parts = case_root.relative_to(CASES_ROOT).parts if CASES_ROOT in case_root.parents else ()
    kind = parts[0] if parts else "unknown"
    case_id = case_root.name
    return CasePaths(case_id=case_id, kind=kind, root=case_root, input_path=input_path, meta_path=meta_path, expect_dir=expect_dir)


def next_generated_case_number() -> int:
    max_number = 0
    if GENERATED_CASES_ROOT.exists():
        for child in GENERATED_CASES_ROOT.iterdir():
            if not child.is_dir():
                continue
            match = _GENERATED_CASE_RE.fullmatch(child.name)
            if match:
                max_number = max(max_number, int(match.group(1)))
    return max_number + 1


def format_generated_case_id(number: int) -> str:
    return f"gen_{number:06d}"


def create_case(case_root: Path, source: str, meta: dict[str, Any]) -> CasePaths:
    case_root.mkdir(parents=True, exist_ok=False)
    expect_dir = case_root / "expect"
    expect_dir.mkdir(parents=True, exist_ok=True)

    input_path = case_root / "input.sy"
    meta_path = case_root / "meta.json"
    input_path.write_text(source.replace("\r\n", "\n"), encoding="utf-8", newline="\n")
    meta_path.write_text(json.dumps(meta, indent=2, sort_keys=True) + "\n", encoding="utf-8", newline="\n")

    return load_case(case_root)


def artifact_dir_for(case: CasePaths) -> Path:
    target = ARTIFACTS_ROOT / case.case_id
    target.mkdir(parents=True, exist_ok=True)
    return target


def relative_to_repo(path: Path) -> str:
    return path.resolve().relative_to(REPO_ROOT).as_posix()
