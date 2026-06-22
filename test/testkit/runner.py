from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from testkit.case_store import CasePaths, artifact_dir_for, relative_to_repo
from testkit.snapshot import bless_file, build_diff, compare_text, read_text, write_text


def actual_filename(stage_name: str) -> str:
    return {
        "lexer": "lexer.actual.txt",
        "parser": "parser.actual.json",
        "ir": "ir.actual.txt",
        "target": "target.actual.s",
    }[stage_name]


def expected_filename(stage_name: str) -> str:
    return {
        "lexer": "lexer.txt",
        "parser": "parser.json",
        "ir": "ir.txt",
        "target": "target.s",
    }[stage_name]


def run_stage(case: CasePaths, stage: Any) -> dict[str, Any]:
    artifact_dir = artifact_dir_for(case)
    actual_path = artifact_dir / actual_filename(stage.stage_name)
    expected_path = case.expect_dir / expected_filename(stage.stage_name)
    stdout_path = artifact_dir / "stdout.txt"
    stderr_path = artifact_dir / "stderr.txt"
    exitcode_path = artifact_dir / "exitcode.txt"
    diff_path = artifact_dir / f"{stage.stage_name}.diff.txt"
    report_path = artifact_dir / "report.json"

    result = stage.run(case)
    write_text(actual_path, result.content)
    write_text(stdout_path, result.stdout)
    write_text(stderr_path, result.stderr)
    write_text(exitcode_path, f"{result.exitcode}\n")

    status = "STUB"
    if expected_path.exists():
        expected_text = read_text(expected_path)
        actual_text = read_text(actual_path)
        if compare_text(expected_text, actual_text):
            status = "PASS"
            if diff_path.exists():
                diff_path.unlink()
        else:
            status = "FAIL"
            write_text(
                diff_path,
                build_diff(
                    expected_text,
                    actual_text,
                    f"expect/{expected_filename(stage.stage_name)}",
                    f"artifacts/{actual_filename(stage.stage_name)}",
                ),
            )
    elif not result.stub:
        status = "NO_BASELINE"

    report = {
        "case_id": case.case_id,
        "case_path": case.relative_root(),
        "expected_path": relative_to_repo(expected_path) if expected_path.exists() else None,
        "actual_path": relative_to_repo(actual_path),
        "diff_path": relative_to_repo(diff_path) if diff_path.exists() else None,
        "exitcode": result.exitcode,
        "stage": stage.stage_name,
        "status": status,
        "stub": result.stub,
        "stub_reason": result.stub_reason,
    }
    report_path.write_text(json.dumps(report, indent=2, sort_keys=True) + "\n", encoding="utf-8", newline="\n")
    return report


def bless_stage(case: CasePaths, stage_name: str) -> Path:
    artifact_dir = artifact_dir_for(case)
    actual_path = artifact_dir / actual_filename(stage_name)
    if not actual_path.exists():
        raise FileNotFoundError(f"missing actual artifact for bless: {actual_path}")
    expected_path = case.expect_dir / expected_filename(stage_name)
    bless_file(actual_path, expected_path)
    return expected_path
