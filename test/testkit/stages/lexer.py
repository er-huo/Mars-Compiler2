from __future__ import annotations

import re

from testkit.case_store import CasePaths
from testkit.stages.base import BaseStage, StageResult

_TOKEN_PATTERN = re.compile(
    r"\bint\b|\bconst\b|\bif\b|\belse\b|\bwhile\b|\bbreak\b|\bcontinue\b|\breturn\b|[A-Za-z_][A-Za-z0-9_]*|\d+|==|!=|<=|>=|&&|\|\||[+\-*/%<>=;(),{}\[\]]"
)

_KEYWORDS = {
    "int": "INTTK",
    "const": "CONSTTK",
    "if": "IFTK",
    "else": "ELSETK",
    "while": "WHILETK",
    "break": "BREAKTK",
    "continue": "CONTINUETK",
    "return": "RETURNTK",
}

_PUNCT = {
    "+": "PLUS",
    "-": "MINU",
    "*": "MULT",
    "/": "DIV",
    "%": "MOD",
    "=": "ASSIGN",
    "==": "EQL",
    "!=": "NEQ",
    "<": "LSS",
    "<=": "LEQ",
    ">": "GRE",
    ">=": "GEQ",
    "&&": "AND",
    "||": "OR",
    "(": "LPARENT",
    ")": "RPARENT",
    "[": "LBRACK",
    "]": "RBRACK",
    "{": "LBRACE",
    "}": "RBRACE",
    ",": "COMMA",
    ";": "SEMICN",
}


class LexerStage(BaseStage):
    stage_name = "lexer"

    def run(self, case: CasePaths) -> StageResult:
        source = case.input_path.read_text(encoding="utf-8")
        lines: list[str] = []
        for token in _TOKEN_PATTERN.findall(source):
            if token.isdigit():
                kind = "INTCON"
            elif token in _KEYWORDS:
                kind = _KEYWORDS[token]
            elif token in _PUNCT:
                kind = _PUNCT[token]
            else:
                kind = "IDENFR"
            lines.append(f"{kind} {token}")
        lines.append("EOF EOF")
        return StageResult(content="\n".join(lines) + "\n")
