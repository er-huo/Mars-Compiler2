from __future__ import annotations

from dataclasses import dataclass
import random
from pathlib import Path

from testkit.case_store import GENERATED_CASES_ROOT, create_case, format_generated_case_id, next_generated_case_number, relative_to_repo


@dataclass(frozen=True)
class GeneratedCase:
    case_id: str
    root: Path


class SysYGenerator:
    def __init__(self, seed: int, profile: str = "basic") -> None:
        self._seed = seed
        self._profile = profile
        self._random = random.Random(seed)

    def generate(self, count: int) -> list[GeneratedCase]:
        start = next_generated_case_number()
        cases: list[GeneratedCase] = []
        for offset in range(count):
            number = start + offset
            case_id = format_generated_case_id(number)
            source, tags = self._build_program(case_id)
            meta = {
                "generator": "template-v1",
                "id": case_id,
                "kind": "generated",
                "profile": self._profile,
                "seed": self._seed,
                "tags": tags,
            }
            case = create_case(GENERATED_CASES_ROOT / case_id, source, meta)
            cases.append(GeneratedCase(case_id=case.case_id, root=case.root))
        return cases

    def _build_program(self, case_id: str) -> tuple[str, list[str]]:
        template = self._random.choice(
            [
                self._return_constant_program,
                self._local_assign_program,
                self._if_else_program,
                self._while_program,
            ]
        )
        return template(case_id)

    def _return_constant_program(self, case_id: str) -> tuple[str, list[str]]:
        value = self._random.randint(0, 20)
        source = f"int main() {{\n    return {value};\n}}\n"
        return source, ["int", "return", "const"]

    def _local_assign_program(self, case_id: str) -> tuple[str, list[str]]:
        lhs = self._random.randint(1, 9)
        rhs = self._random.randint(1, 9)
        source = (
            "int main() {\n"
            f"    int a = {lhs};\n"
            f"    a = a + {rhs};\n"
            "    return a;\n"
            "}\n"
        )
        return source, ["int", "assign", "return"]

    def _if_else_program(self, case_id: str) -> tuple[str, list[str]]:
        pivot = self._random.randint(2, 8)
        value = self._random.randint(0, 10)
        source = (
            "int main() {\n"
            f"    int a = {value};\n"
            f"    if (a < {pivot}) {{\n"
            "        return a + 1;\n"
            "    } else {\n"
            "        return a - 1;\n"
            "    }\n"
            "}\n"
        )
        return source, ["if", "else", "return"]

    def _while_program(self, case_id: str) -> tuple[str, list[str]]:
        limit = self._random.randint(2, 6)
        source = (
            "int main() {\n"
            "    int i = 0;\n"
            "    int sum = 0;\n"
            f"    while (i < {limit}) {{\n"
            "        sum = sum + i;\n"
            "        i = i + 1;\n"
            "    }\n"
            "    return sum;\n"
            "}\n"
        )
        return source, ["while", "assign", "return"]


def generate_cases(count: int, seed: int, profile: str = "basic") -> list[str]:
    generator = SysYGenerator(seed=seed, profile=profile)
    return [relative_to_repo(case.root) for case in generator.generate(count)]
