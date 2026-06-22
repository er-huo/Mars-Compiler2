from __future__ import annotations

from testkit.case_store import CasePaths
from testkit.stages.base import BaseStage


class IRStage(BaseStage):
    stage_name = "ir"

    def run(self, case: CasePaths):
        source = case.input_path.read_text(encoding="utf-8")
        line_count = len(source.splitlines())
        content = (
            f"; stub ir for {case.case_id}\n"
            f"; lines = {line_count}\n"
            "; real LLVM-like IR emitter is not implemented yet\n"
        )
        return self._stub(case, content, "ir checker is a placeholder until the IR layer exists")
