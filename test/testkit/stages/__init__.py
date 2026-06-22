from testkit.stages.ir import IRStage
from testkit.stages.lexer import LexerStage
from testkit.stages.parser import ParserStage
from testkit.stages.target import TargetStage


def get_stage(name: str):
    mapping = {
        "lexer": LexerStage,
        "parser": ParserStage,
        "ir": IRStage,
        "target": TargetStage,
    }
    try:
        return mapping[name]()
    except KeyError as exc:
        raise ValueError(f"unknown stage: {name}") from exc
