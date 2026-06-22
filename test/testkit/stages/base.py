from __future__ import annotations

from dataclasses import dataclass

from testkit.case_store import CasePaths


@dataclass(frozen=True)
class StageResult:
    content: str
    stdout: str = ""
    stderr: str = ""
    exitcode: int = 0
    stub: bool = False
    stub_reason: str | None = None


class BaseStage:
    stage_name: str = "base"

    def run(self, case: CasePaths) -> StageResult:
        raise NotImplementedError

    def _stub(self, case: CasePaths, content: str, reason: str) -> StageResult:
        return StageResult(content=content, stub=True, stub_reason=reason)
