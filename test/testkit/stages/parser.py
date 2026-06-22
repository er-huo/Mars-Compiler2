from __future__ import annotations

import json

from testkit.case_store import CasePaths
from testkit.stages.base import BaseStage


class ParserStage(BaseStage):
    stage_name = "parser"

    def run(self, case: CasePaths):
        source = case.input_path.read_text(encoding="utf-8")
        summary = {
            "case_id": case.case_id,
            "node": "CompUnit",
            "stats": {
                "line_count": len(source.splitlines()),
                "char_count": len(source),
                "has_if": "if" in source,
                "has_while": "while" in source,
                "has_return": "return" in source,
            },
            "stub": True,
        }
        return self._stub(
            case,
            json.dumps(summary, indent=2, sort_keys=True) + "\n",
            "parser checker is a placeholder until the real parser exists",
        )
