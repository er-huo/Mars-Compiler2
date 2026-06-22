from __future__ import annotations

from testkit.case_store import CasePaths
from testkit.stages.base import BaseStage


class TargetStage(BaseStage):
    stage_name = "target"

    def run(self, case: CasePaths):
        content = (
            f"# stub target for {case.case_id}\n"
            ".text\n"
            ".globl main\n"
            "main:\n"
            "    # real code generation is not implemented yet\n"
            "    ret\n"
        )
        return self._stub(case, content, "target checker is a placeholder until the backend exists")
