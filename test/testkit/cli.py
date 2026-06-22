from __future__ import annotations

import argparse
from pathlib import Path
import sys

if __package__ in {None, ""}:
    sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from testkit.case_store import load_case, relative_to_repo
from testkit.generator import generate_cases
from testkit.runner import bless_stage, run_stage
from testkit.stages import get_stage


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Minimal testkit for Mars-Compiler")
    subparsers = parser.add_subparsers(dest="command", required=True)

    gen_parser = subparsers.add_parser("gen", help="generate SysY cases")
    gen_parser.add_argument("--count", type=int, default=1)
    gen_parser.add_argument("--seed", type=int, default=42)
    gen_parser.add_argument("--profile", default="basic")

    run_parser = subparsers.add_parser("run", help="run a stage against one case")
    run_parser.add_argument("stage", choices=["lexer", "parser", "ir", "target"])
    run_parser.add_argument("case_path")

    bless_parser = subparsers.add_parser("bless", help="promote actual output to expected")
    bless_parser.add_argument("stage", choices=["lexer", "parser", "ir", "target"])
    bless_parser.add_argument("case_path")

    return parser


def cmd_gen(args: argparse.Namespace) -> int:
    created = generate_cases(count=args.count, seed=args.seed, profile=args.profile)
    for path in created:
        print(path)
    return 0


def cmd_run(args: argparse.Namespace) -> int:
    case = load_case(args.case_path)
    stage = get_stage(args.stage)
    report = run_stage(case, stage)
    print(f"[{report['status']}] {report['stage']} {report['case_id']}")
    print(report["actual_path"])
    if report["diff_path"]:
        print(report["diff_path"])
    return 0 if report["status"] in {"PASS", "STUB", "NO_BASELINE"} else 1


def cmd_bless(args: argparse.Namespace) -> int:
    case = load_case(args.case_path)
    expected_path = bless_stage(case, args.stage)
    print(relative_to_repo(expected_path))
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    if args.command == "gen":
        return cmd_gen(args)
    if args.command == "run":
        return cmd_run(args)
    if args.command == "bless":
        return cmd_bless(args)
    parser.error(f"unknown command: {args.command}")
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
