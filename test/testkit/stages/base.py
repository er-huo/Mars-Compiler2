from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path

from testkit.case_store import CasePaths


@dataclass(frozen=True)
class StageResult:
    content: str
    stdout: str = ""
    stderr: str = ""
    exitcode: int = 0
    stub: bool = False
    stub_reason: str | None = None
    failed: bool = False
    failure_reason: str | None = None
    output_path: Path | None = None
    comparison_mode: str = "snapshot"
    reference_content: str | None = None
    reference_output_path: Path | None = None
    reference_stdout: str = ""
    reference_stderr: str = ""
    reference_exitcode: int = 0
    reference_failed: bool = False
    reference_failure_reason: str | None = None
    actual_label: str | None = None
    reference_label: str | None = None
    actual_path_label: str | None = None
    reference_path_label: str | None = None
    can_bless: bool = True
    bless_reason: str | None = None
    details: dict[str, str | int | bool | None] | None = None


class BaseStage:
    stage_name: str = "base"

    def run(self, case: CasePaths) -> StageResult:
        raise NotImplementedError

    def _stub(self, case: CasePaths, content: str, reason: str) -> StageResult:
        return StageResult(content=content, stub=True, stub_reason=reason)
