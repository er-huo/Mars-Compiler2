from __future__ import annotations

from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import html
import json
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, quote, urlencode, unquote, urlparse, urlunparse

from testkit.case_store import CASES_ROOT, CasePaths, delete_generated_case, list_cases, load_case, relative_to_repo
from testkit.generator import generate_cases
from testkit.runner import (
    actual_filename,
    compare_stage,
    delete_actual_outputs,
    delete_expected,
    expected_filename,
    generate_expected,
    load_stage_report,
    run_actual,
    run_stage,
    stage_paths,
)
from testkit.snapshot import read_text
from testkit.stages import get_stage

STAGES = ("lexer", "parser", "ir", "target")
KINDS = ("all", "manual", "generated")
HTML_CONTENT_TYPE = "text/html; charset=utf-8"
TEXT_CONTENT_TYPE = "text/plain; charset=utf-8"


def serve(port: int = 8000, host: str = "127.0.0.1") -> None:
    server = ThreadingHTTPServer((host, port), TestkitUIHandler)
    print(f"Serving testkit UI at http://{host}:{port}")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopping testkit UI")
    finally:
        server.server_close()


def normalize_stage(value: str | None) -> str:
    return value if value in STAGES else "lexer"


def normalize_kind(value: str | None) -> str:
    return value if value in KINDS else "all"


def cases_kind(value: str) -> str | None:
    return None if value == "all" else value


def esc(value: Any) -> str:
    return html.escape(str(value), quote=True)


def badge(status: str) -> str:
    return f'<span class="badge badge-{esc(status.lower())}">{esc(status)}</span>'


def read_optional_text(path: Path | None) -> str | None:
    if path is None or not path.exists():
        return None
    return read_text(path)


def read_optional_json(path: Path | None) -> dict[str, Any] | None:
    if path is None or not path.exists():
        return None
    return json.loads(path.read_text(encoding="utf-8"))


def report_paths(case: CasePaths, stage_name: str) -> dict[str, Path | None]:
    return stage_paths(case, stage_name)


def load_report(case: CasePaths, stage_name: str) -> tuple[dict[str, Any] | None, str | None]:
    try:
        return load_stage_report(case, stage_name), None
    except json.JSONDecodeError as exc:
        return None, f"invalid {stage_name}.report.json: {exc}"


def note_from_report(report: dict[str, Any] | None, error: str | None = None) -> str:
    if error:
        return error
    if not report:
        return ""
    return str(
        report.get("failure_reason")
        or report.get("stub_reason")
        or report.get("message")
        or report.get("bless_reason")
        or ""
    )


def build_url(path: str, **params: str | None) -> str:
    filtered = {key: value for key, value in params.items() if value is not None}
    query = urlencode(filtered)
    return f"{path}?{query}" if query else path


def append_message(url: str, message: str) -> str:
    parsed = urlparse(url)
    query = parse_qs(parsed.query)
    query["message"] = [message]
    encoded = urlencode({key: values[-1] for key, values in query.items()})
    return urlunparse(("", "", parsed.path or "/", "", encoded, ""))


def sanitize_next(url: str | None, fallback: str) -> str:
    if not url or not url.startswith("/") or url.startswith("//") or "\r" in url or "\n" in url:
        return fallback
    return url


def validate_case_id(case_id: str) -> str:
    if case_id in {"", ".", ".."} or Path(case_id).name != case_id:
        raise ValueError(f"invalid case_id: {case_id}")
    return case_id


def parse_segments(path: str) -> list[str]:
    if path == "/":
        return []
    return [unquote(segment) for segment in path.strip("/").split("/") if segment]


def load_case_by_identity(kind: str, case_id: str) -> CasePaths:
    if kind not in {"manual", "generated"}:
        raise ValueError(f"unknown case kind: {kind}")
    return load_case(CASES_ROOT / kind / validate_case_id(case_id))


def render_select_options(options: tuple[str, ...], selected: str) -> str:
    return "".join(
        f'<option value="{esc(option)}"{" selected" if option == selected else ""}>{esc(option)}</option>'
        for option in options
    )


def raw_url(case: CasePaths, view: str, stage: str | None = None) -> str:
    path = f"/cases/{quote(case.kind)}/{quote(case.case_id)}/raw/{quote(view)}"
    return build_url(path, stage=stage) if stage is not None else path


def detail_url(case: CasePaths, stage: str, scope: str) -> str:
    return build_url(f"/cases/{quote(case.kind)}/{quote(case.case_id)}", stage=stage, scope=scope)


def home_url(stage: str, kind: str) -> str:
    return build_url("/", stage=stage, kind=kind)


def is_lexer(stage_name: str) -> bool:
    return stage_name == "lexer"


def form_button(action: str, label: str, hidden_fields: dict[str, str], *, confirm: str | None = None) -> str:
    hidden_inputs = "".join(
        f'<input type="hidden" name="{esc(name)}" value="{esc(value)}">' for name, value in hidden_fields.items()
    )
    confirm_attr = f' onclick="return confirm({json.dumps(confirm)})"' if confirm else ""
    return (
        f'<form method="post" action="{esc(action)}" class="inline">'
        f"{hidden_inputs}"
        f'<button type="submit"{confirm_attr}>{esc(label)}</button>'
        "</form>"
    )


def render_home(stage_name: str, kind: str, message: str | None) -> str:
    cases = list_cases(kind=cases_kind(kind))
    current_home_url = home_url(stage_name, kind)
    stage_options = render_select_options(STAGES, stage_name)
    kind_options = render_select_options(KINDS, kind)
    lexer_mode = is_lexer(stage_name)

    rows: list[str] = []
    for case in cases:
        meta = case.read_meta()
        tags = meta.get("tags") or []
        report, report_error = load_report(case, stage_name)
        status = str(report.get("status")) if report else "NOT_RUN"
        note = note_from_report(report, report_error) or "-"
        case_detail_url = detail_url(case, stage_name, kind)
        hidden = {
            "kind": case.kind,
            "case_id": case.case_id,
            "stage": stage_name,
            "next": current_home_url,
        }

        actions = [f'<a href="{esc(case_detail_url)}">View</a>']
        if lexer_mode:
            actions.extend(
                [
                    form_button("/actions/generate-expected", "Generate Expected", hidden),
                    form_button("/actions/run-java", "Run Java", hidden),
                    form_button("/actions/compare", "Compare", hidden),
                    form_button("/actions/delete-expected", "Delete Expected", hidden, confirm="Delete lexer expected file?"),
                    form_button("/actions/delete-actual", "Delete Actual", hidden, confirm="Delete lexer actual outputs?"),
                ]
            )
            if case.kind == "generated":
                actions.append(
                    form_button("/actions/delete-case", "Delete Case", hidden, confirm="Delete this generated case and its artifacts?")
                )
        else:
            actions.append(form_button("/actions/run", "Run", hidden))
            if case.kind == "generated":
                actions.append(
                    form_button("/actions/delete-case", "Delete Case", hidden, confirm="Delete this generated case and its artifacts?")
                )

        rows.append(
            "<tr>"
            f"<td>{esc(case.kind)}</td>"
            f"<td><a href=\"{esc(case_detail_url)}\">{esc(case.case_id)}</a></td>"
            f"<td>{esc(', '.join(str(tag) for tag in tags))}</td>"
            f"<td>{badge(status)}</td>"
            f"<td>{esc(note)}</td>"
            f"<td><div class=\"actions\">{''.join(actions)}</div></td>"
            "</tr>"
        )

    table_body = "".join(rows) if rows else '<tr><td colspan="6" class="empty">no cases found</td></tr>'
    toolbar_actions = [
        form_button(
            "/actions/generate-cases",
            "Generate Cases",
            {"stage": stage_name, "kind": kind, "count": "1", "seed": "42", "profile": "basic"},
        )
    ]
    if lexer_mode:
        toolbar_actions.extend(
            [
                form_button("/actions/generate-expected-all", "Generate Expected All", {"stage": stage_name, "kind": kind}),
                form_button("/actions/run-java-all", "Run Java All", {"stage": stage_name, "kind": kind}),
                form_button("/actions/compare-all", "Compare All", {"stage": stage_name, "kind": kind}),
            ]
        )
        mode_note = '<p class="subtle">lexer 现在走 expect / actual / diff 三段式：先生成 Python expected，再跑 Java，再 Compare。</p>'
    else:
        toolbar_actions.append(form_button("/actions/run-all", "Run All", {"stage": stage_name, "kind": kind}))
        mode_note = '<p class="subtle">parser / ir / target 仍保留 Run / Run All；Web UI 不再提供 Bless。</p>'

    message_html = f'<p class="flash">{esc(message)}</p>' if message else ""
    table = (
        '<div class="card">'
        '<h2>Cases</h2>'
        '<table>'
        '<thead><tr><th>kind</th><th>case</th><th>tags</th><th>stage status</th><th>note</th><th>actions</th></tr></thead>'
        f"<tbody>{table_body}</tbody>"
        '</table>'
        '</div>'
    )
    return render_page(
        "Mars-Compiler Testkit UI",
        f"""
        <h1>Mars-Compiler Testkit UI</h1>
        <p class=\"subtle\">本地 Web 界面，直接复用现有 Python testkit 的 case、artifact 和 run/compare 逻辑。</p>
        {message_html}
        <div class=\"card\">
          <div class=\"toolbar\">
            <form method=\"get\" action=\"/\">
              <label>stage
                <select name=\"stage\">{stage_options}</select>
              </label>
              <label>kind
                <select name=\"kind\">{kind_options}</select>
              </label>
              <button type=\"submit\">Apply</button>
            </form>
            {''.join(toolbar_actions)}
          </div>
          {mode_note}
        </div>
        {table}
        """,
    )


def render_case_detail(case: CasePaths, stage_name: str, scope: str, message: str | None) -> str:
    paths = report_paths(case, stage_name)
    meta = case.read_meta()
    report, report_error = load_report(case, stage_name)
    status = str(report.get("status")) if report else "NOT_RUN"
    note = note_from_report(report, report_error) or "-"
    comparison_mode = str(report.get("comparison_mode")) if report else ("oracle_snapshot" if is_lexer(stage_name) else "snapshot")
    stdout_text = read_optional_text(paths["stdout"])
    stderr_text = read_optional_text(paths["stderr"])
    exitcode_text = (read_optional_text(paths["exitcode"]) or "").strip()
    current_url = detail_url(case, stage_name, scope)
    back_url = home_url(stage_name, scope)
    tags_text = ", ".join(str(tag) for tag in meta.get("tags") or []) or "-"
    hidden = {
        "kind": case.kind,
        "case_id": case.case_id,
        "stage": stage_name,
        "next": current_url,
    }

    actions = [f'<a href="{esc(back_url)}">Back</a>']
    if is_lexer(stage_name):
        actions.extend(
            [
                form_button("/actions/generate-expected", "Generate Expected", hidden),
                form_button("/actions/run-java", "Run Java", hidden),
                form_button("/actions/compare", "Compare", hidden),
                form_button("/actions/delete-expected", "Delete Expected", hidden, confirm="Delete lexer expected file?"),
                form_button("/actions/delete-actual", "Delete Actual", hidden, confirm="Delete lexer actual outputs?"),
            ]
        )
    else:
        actions.append(form_button("/actions/run", "Run", hidden))
    if case.kind == "generated":
        actions.append(form_button("/actions/delete-case", "Delete Case", hidden, confirm="Delete this generated case and its artifacts?"))

    sections = [
        render_text_section("input.sy", relative_to_repo(case.input_path), read_optional_text(case.input_path), raw_url(case, "input")),
        render_text_section("expect", relative_to_repo(paths["expected"]), read_optional_text(paths["expected"]), raw_url(case, "expect", stage_name)),
        render_text_section("actual", relative_to_repo(paths["actual"]), read_optional_text(paths["actual"]), raw_url(case, "actual", stage_name)),
        render_text_section("diff", relative_to_repo(paths["diff"]), read_optional_text(paths["diff"]), raw_url(case, "diff", stage_name)),
        render_text_section("stdout", relative_to_repo(paths["stdout"]), stdout_text),
        render_text_section("stderr", relative_to_repo(paths["stderr"]), stderr_text),
    ]

    stage_output_html = ""
    if report and report.get("stage_output_path"):
        stage_output_html = f"<li><strong>stage output path</strong> {esc(report['stage_output_path'])}</li>"
    exitcode_html = f"<li><strong>exitcode</strong> {esc(exitcode_text or '(empty)')}</li>" if read_optional_text(paths["exitcode"]) is not None else ""
    mode_note = (
        '<p class="subtle">lexer: Generate Expected -> Run Java -> Compare。</p>'
        if is_lexer(stage_name)
        else '<p class="subtle">snapshot stage: Run 会直接生成 actual 并比较 expect。</p>'
    )
    message_html = f'<p class="flash">{esc(message)}</p>' if message else ""
    return render_page(
        f"{case.kind}/{case.case_id}",
        f"""
        <h1>{esc(case.case_id)}</h1>
        <p class=\"subtle\">{esc(case.kind)} case</p>
        {message_html}
        <div class=\"card\">
          <div class=\"actions\">{''.join(actions)}</div>
          {mode_note}
        </div>
        <div class=\"card\">
          <div class=\"grid\">
            <ul class=\"meta\">
              <li><strong>case path</strong> {esc(case.relative_root())}</li>
              <li><strong>kind</strong> {esc(case.kind)}</li>
              <li><strong>tags</strong> {esc(tags_text)}</li>
              <li><strong>selected stage</strong> {esc(stage_name)}</li>
            </ul>
            <ul class=\"meta\">
              <li><strong>comparison mode</strong> {esc(comparison_mode)}</li>
              <li><strong>stage report</strong> {badge(status)}</li>
              <li><strong>note</strong> {esc(note)}</li>
              {exitcode_html}
              {stage_output_html}
            </ul>
          </div>
        </div>
        {''.join(sections)}
        """,
    )


def render_text_section(title: str, path_label: str, content: str | None, raw_href: str | None = None) -> str:
    links: list[str] = []
    if raw_href is not None:
        links.append(f'<a href="{esc(raw_href)}">raw</a>')
    header_suffix = f' · {" · ".join(links)}' if links else ""
    if content is None:
        body = '<p class="empty">not available</p>'
    elif content == "":
        body = '<p class="empty">(empty)</p>'
    else:
        body = f"<pre>{esc(content)}</pre>"
    return (
        '<section class="panel">'
        f"<h2>{esc(title)}</h2>"
        f"<p class=\"path\">{esc(path_label)}{header_suffix}</p>"
        f"{body}"
        "</section>"
    )


def render_page(title: str, body: str) -> str:
    return f"""<!DOCTYPE html>
<html lang=\"zh-CN\">
<head>
  <meta charset=\"utf-8\">
  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">
  <title>{esc(title)}</title>
  <style>
    :root {{ color-scheme: light dark; }}
    body {{ font-family: ui-sans-serif, system-ui, sans-serif; margin: 0; background: #111827; color: #e5e7eb; }}
    main {{ max-width: 1280px; margin: 0 auto; padding: 24px; }}
    a {{ color: #93c5fd; text-decoration: none; }}
    a:hover {{ text-decoration: underline; }}
    h1, h2 {{ margin: 0 0 12px; }}
    p {{ margin: 8px 0; }}
    .subtle {{ color: #9ca3af; }}
    .flash {{ padding: 12px 14px; border-radius: 8px; background: #1d4ed8; color: white; margin: 16px 0; }}
    .card, .panel {{ background: #1f2937; border: 1px solid #374151; border-radius: 12px; padding: 16px; margin: 16px 0; }}
    .toolbar {{ display: flex; flex-wrap: wrap; gap: 12px; align-items: end; }}
    .toolbar form {{ display: inline-flex; flex-wrap: wrap; gap: 8px; align-items: end; margin: 0; }}
    label {{ display: inline-flex; flex-direction: column; gap: 6px; font-size: 14px; }}
    select, button, input {{ font: inherit; padding: 8px 10px; border-radius: 8px; border: 1px solid #4b5563; background: #111827; color: inherit; }}
    button {{ cursor: pointer; }}
    table {{ width: 100%; border-collapse: collapse; margin-top: 12px; }}
    th, td {{ text-align: left; padding: 10px; border-top: 1px solid #374151; vertical-align: top; }}
    th {{ color: #9ca3af; font-weight: 600; }}
    .actions {{ display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }}
    .inline {{ display: inline; margin: 0; }}
    .badge {{ display: inline-block; padding: 3px 8px; border-radius: 999px; font-size: 12px; font-weight: 700; }}
    .badge-pass {{ background: #14532d; color: #bbf7d0; }}
    .badge-fail {{ background: #7f1d1d; color: #fecaca; }}
    .badge-error {{ background: #7c2d12; color: #fed7aa; }}
    .badge-stub {{ background: #3730a3; color: #c7d2fe; }}
    .badge-no_baseline {{ background: #92400e; color: #fde68a; }}
    .badge-not_run {{ background: #374151; color: #d1d5db; }}
    .badge-expected_ready, .badge-actual_ready, .badge-ready_to_compare, .badge-generated {{ background: #0f766e; color: #ccfbf1; }}
    .grid {{ display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 16px; }}
    .meta {{ list-style: none; padding: 0; margin: 0; display: grid; gap: 8px; }}
    .meta strong {{ color: #9ca3af; }}
    .path {{ color: #9ca3af; font-size: 14px; word-break: break-all; }}
    .empty {{ color: #9ca3af; font-style: italic; }}
    pre {{ margin: 0; white-space: pre-wrap; word-break: break-word; overflow-x: auto; background: #111827; border: 1px solid #374151; border-radius: 8px; padding: 12px; }}
  </style>
</head>
<body>
  <main>
    {body}
  </main>
</body>
</html>
"""


def text_response(path: Path | None) -> tuple[int, str]:
    content = read_optional_text(path)
    if content is None:
        return 404, "not available\n"
    return 200, content


def summarize_counts(counts: dict[str, int]) -> str:
    if not counts:
        return "no cases"
    return " ".join(f"{key}={counts[key]}" for key in sorted(counts))


class TestkitUIHandler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        query = parse_qs(parsed.query)
        stage_name = normalize_stage(query.get("stage", [None])[-1])
        message = query.get("message", [None])[-1]
        segments = parse_segments(parsed.path)

        try:
            if not segments:
                kind = normalize_kind(query.get("kind", [None])[-1])
                self.send_html(200, render_home(stage_name, kind, message))
                return

            if len(segments) == 3 and segments[0] == "cases":
                case = load_case_by_identity(segments[1], segments[2])
                scope = normalize_kind(query.get("scope", [case.kind])[-1])
                self.send_html(200, render_case_detail(case, stage_name, scope, message))
                return

            if len(segments) == 5 and segments[0] == "cases" and segments[3] == "raw":
                case = load_case_by_identity(segments[1], segments[2])
                view = segments[4]
                paths = report_paths(case, stage_name)
                if view == "input":
                    status, content = text_response(case.input_path)
                elif view == "expect":
                    status, content = text_response(paths["expected"])
                elif view == "actual":
                    status, content = text_response(paths["actual"])
                elif view == "diff":
                    status, content = text_response(paths["diff"])
                else:
                    self.send_error(404, f"unknown raw view: {view}")
                    return
                self.send_text(status, content)
                return

            self.send_error(404, f"unknown path: {parsed.path}")
        except FileNotFoundError as exc:
            self.send_error(404, str(exc))
        except ValueError as exc:
            self.send_error(400, str(exc))
        except Exception as exc:
            self.send_error(500, str(exc))

    def do_POST(self) -> None:
        parsed = urlparse(self.path)
        try:
            form = self.read_form()
            if parsed.path == "/actions/run":
                self.handle_run(form)
                return
            if parsed.path == "/actions/run-all":
                self.handle_run_all(form)
                return
            if parsed.path == "/actions/generate-cases":
                self.handle_generate_cases(form)
                return
            if parsed.path == "/actions/generate-expected":
                self.handle_generate_expected(form)
                return
            if parsed.path == "/actions/run-java":
                self.handle_run_java(form)
                return
            if parsed.path == "/actions/compare":
                self.handle_compare(form)
                return
            if parsed.path == "/actions/delete-expected":
                self.handle_delete_expected(form)
                return
            if parsed.path == "/actions/delete-actual":
                self.handle_delete_actual(form)
                return
            if parsed.path == "/actions/delete-case":
                self.handle_delete_case(form)
                return
            if parsed.path == "/actions/generate-expected-all":
                self.handle_generate_expected_all(form)
                return
            if parsed.path == "/actions/run-java-all":
                self.handle_run_java_all(form)
                return
            if parsed.path == "/actions/compare-all":
                self.handle_compare_all(form)
                return
            self.send_error(404, f"unknown action: {parsed.path}")
        except FileNotFoundError as exc:
            self.send_error(404, str(exc))
        except ValueError as exc:
            self.send_error(400, str(exc))
        except Exception as exc:
            self.send_error(500, str(exc))

    def read_form(self) -> dict[str, list[str]]:
        length = int(self.headers.get("Content-Length", "0"))
        payload = self.rfile.read(length).decode("utf-8")
        return parse_qs(payload, keep_blank_values=True)

    def form_value(self, form: dict[str, list[str]], name: str, default: str | None = None) -> str | None:
        values = form.get(name)
        if not values:
            return default
        return values[-1]

    def require_stage(self, form: dict[str, list[str]]) -> str:
        stage_name = self.form_value(form, "stage")
        if stage_name not in STAGES:
            raise ValueError(f"unknown stage: {stage_name}")
        return str(stage_name)

    def require_kind(self, form: dict[str, list[str]]) -> str:
        kind = self.form_value(form, "kind")
        if kind not in {"manual", "generated"}:
            raise ValueError(f"unknown case kind: {kind}")
        return str(kind)

    def load_case_from_form(self, form: dict[str, list[str]]) -> tuple[CasePaths, str, str, str]:
        kind = self.require_kind(form)
        stage_name = self.require_stage(form)
        case_id = self.form_value(form, "case_id")
        if not case_id:
            raise ValueError("missing case_id")
        case = load_case_by_identity(kind, case_id)
        fallback = detail_url(case, stage_name, kind)
        next_url = sanitize_next(self.form_value(form, "next"), fallback)
        return case, stage_name, kind, next_url

    def handle_run(self, form: dict[str, list[str]]) -> None:
        case, stage_name, _, next_url = self.load_case_from_form(form)
        report = run_stage(case, get_stage(stage_name))
        note = note_from_report(report)
        message = f"run {stage_name} {case.case_id}: {report['status']}"
        if note:
            message += f" ({note})"
        self.redirect(append_message(next_url, message))

    def handle_run_all(self, form: dict[str, list[str]]) -> None:
        stage_name = self.require_stage(form)
        kind = normalize_kind(self.form_value(form, "kind", "all"))
        cases = list_cases(kind=cases_kind(kind))
        counts: dict[str, int] = {}
        stage = get_stage(stage_name)
        for case in cases:
            report = run_stage(case, stage)
            status = str(report["status"])
            counts[status] = counts.get(status, 0) + 1
        message = f"run-all {stage_name} {kind}: {summarize_counts(counts)}"
        self.redirect(append_message(home_url(stage_name, kind), message))

    def handle_generate_cases(self, form: dict[str, list[str]]) -> None:
        stage_name = normalize_stage(self.form_value(form, "stage", "lexer"))
        kind = normalize_kind(self.form_value(form, "kind", "all"))
        count = int(self.form_value(form, "count", "1") or "1")
        seed = int(self.form_value(form, "seed", "42") or "42")
        profile = str(self.form_value(form, "profile", "basic") or "basic")
        created = generate_cases(count=count, seed=seed, profile=profile)
        message = f"generated {len(created)} cases"
        self.redirect(append_message(home_url(stage_name, kind), message))

    def handle_generate_expected(self, form: dict[str, list[str]]) -> None:
        case, stage_name, _, next_url = self.load_case_from_form(form)
        if not is_lexer(stage_name):
            raise ValueError("generate expected is only available for lexer")
        report = generate_expected(case, get_stage(stage_name))
        self.redirect(append_message(next_url, f"generate expected {case.case_id}: {report['status']}"))

    def handle_run_java(self, form: dict[str, list[str]]) -> None:
        case, stage_name, _, next_url = self.load_case_from_form(form)
        if not is_lexer(stage_name):
            raise ValueError("run java is only available for lexer")
        report = run_actual(case, get_stage(stage_name))
        note = note_from_report(report)
        message = f"run java {case.case_id}: {report['status']}"
        if note:
            message += f" ({note})"
        self.redirect(append_message(next_url, message))

    def handle_compare(self, form: dict[str, list[str]]) -> None:
        case, stage_name, _, next_url = self.load_case_from_form(form)
        report = compare_stage(case, stage_name)
        note = note_from_report(report)
        message = f"compare {stage_name} {case.case_id}: {report['status']}"
        if note:
            message += f" ({note})"
        self.redirect(append_message(next_url, message))

    def handle_delete_expected(self, form: dict[str, list[str]]) -> None:
        case, stage_name, _, next_url = self.load_case_from_form(form)
        if not is_lexer(stage_name):
            raise ValueError("delete expected is only available for lexer")
        delete_expected(case, stage_name)
        self.redirect(append_message(next_url, f"deleted expected for {case.case_id}"))

    def handle_delete_actual(self, form: dict[str, list[str]]) -> None:
        case, stage_name, _, next_url = self.load_case_from_form(form)
        delete_actual_outputs(case, stage_name)
        self.redirect(append_message(next_url, f"deleted actual outputs for {case.case_id} {stage_name}"))

    def handle_delete_case(self, form: dict[str, list[str]]) -> None:
        case, stage_name, kind, _ = self.load_case_from_form(form)
        next_url = self.form_value(form, "next")
        redirect_target = home_url(stage_name, kind)
        if next_url:
            safe_next = sanitize_next(next_url, redirect_target)
            parsed = urlparse(safe_next)
            if parsed.path == "/":
                redirect_target = safe_next
            elif parsed.path.startswith("/cases/"):
                scope = normalize_kind(parse_qs(parsed.query).get("scope", [kind])[-1])
                redirect_target = home_url(stage_name, scope)
        delete_generated_case(case)
        self.redirect(append_message(redirect_target, f"deleted generated case {case.case_id}"))

    def handle_generate_expected_all(self, form: dict[str, list[str]]) -> None:
        stage_name = self.require_stage(form)
        if not is_lexer(stage_name):
            raise ValueError("generate expected all is only available for lexer")
        kind = normalize_kind(self.form_value(form, "kind", "all"))
        stage = get_stage(stage_name)
        counts: dict[str, int] = {}
        for case in list_cases(kind=cases_kind(kind)):
            report = generate_expected(case, stage)
            status = str(report["status"])
            counts[status] = counts.get(status, 0) + 1
        self.redirect(append_message(home_url(stage_name, kind), f"generate-expected-all {kind}: {summarize_counts(counts)}"))

    def handle_run_java_all(self, form: dict[str, list[str]]) -> None:
        stage_name = self.require_stage(form)
        if not is_lexer(stage_name):
            raise ValueError("run java all is only available for lexer")
        kind = normalize_kind(self.form_value(form, "kind", "all"))
        stage = get_stage(stage_name)
        counts: dict[str, int] = {}
        for case in list_cases(kind=cases_kind(kind)):
            report = run_actual(case, stage)
            status = str(report["status"])
            counts[status] = counts.get(status, 0) + 1
        self.redirect(append_message(home_url(stage_name, kind), f"run-java-all {kind}: {summarize_counts(counts)}"))

    def handle_compare_all(self, form: dict[str, list[str]]) -> None:
        stage_name = self.require_stage(form)
        kind = normalize_kind(self.form_value(form, "kind", "all"))
        counts: dict[str, int] = {}
        for case in list_cases(kind=cases_kind(kind)):
            report = compare_stage(case, stage_name)
            status = str(report["status"])
            counts[status] = counts.get(status, 0) + 1
        self.redirect(append_message(home_url(stage_name, kind), f"compare-all {stage_name} {kind}: {summarize_counts(counts)}"))

    def send_html(self, status: int, content: str) -> None:
        payload = content.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", HTML_CONTENT_TYPE)
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    def send_text(self, status: int, content: str) -> None:
        payload = content.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", TEXT_CONTENT_TYPE)
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    def redirect(self, location: str) -> None:
        self.send_response(303)
        self.send_header("Location", location)
        self.end_headers()

    def log_message(self, format: str, *args: object) -> None:
        return
