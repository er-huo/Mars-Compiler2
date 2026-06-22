# Mars-Compiler Testkit

这是一个独立于 `src/` 的最小测试框架骨架，当前目标是先打通：

- 生成 SysY 样例
- 运行分阶段 checker
- 保存 actual 产物
- 对已支持的阶段做回归比较或对拍
- 对 snapshot stages 继续保留 CLI bless 能力

## 目录约定

- `cases/manual/<case_id>/`：手写样例
- `cases/generated/<case_id>/`：自动生成样例
- `artifacts/latest/<case_id>/`：最近一次运行产物

每个 case 至少包含：

- `input.sy`
- `meta.json`
- `expect/`

说明：

- `lexer` 现在走 **expect / actual / diff** 三段式
  - `expect/lexer.txt` 由 Python oracle 生成
  - `lexer.actual.txt` 由 Java compiler 生成
  - `Compare` 负责给出 `PASS / FAIL / ERROR`
- `parser / ir / target` 仍走 **snapshot mode**
  - `Run` / `Run All` 会生成 `actual` 并尝试和 `expect/` 比较
  - CLI 里仍然保留 `bless` / `bless-all`
- Web UI 不再提供 bless 按钮

## 命令

```bash
python test/testkit/cli.py gen --count 3 --seed 42
python test/testkit/cli.py run lexer test/cases/manual/smoke_return
python test/testkit/cli.py run-all lexer --kind manual
python test/testkit/cli.py bless parser test/cases/manual/smoke_return
python test/testkit/cli.py bless-all parser --kind manual
python test/testkit/cli.py web --port 8000
```

## lexer：Python expected vs Java actual

`lexer` 现在不是“bless 当前结果”，而是把 Python oracle 生成的 expected 和 Java compiler 生成的 actual 拆开：

- `Generate Expected`：写 `expect/lexer.txt`
- `Run Java`：写 `test/artifacts/latest/<case_id>/lexer.actual.txt`
- `Compare`：比较 `expect/lexer.txt` 和 `lexer.actual.txt`

CLI 的 `run lexer ...` / `run-all lexer ...` 仍然保留一键行为：

1. 自动生成 expected
2. 运行 Java 生成 actual
3. 立即比较并输出状态

运行后主要会看到：

- `test/cases/<kind>/<case_id>/expect/lexer.txt`
- `test/artifacts/latest/<case_id>/lexer.actual.txt`
- `test/artifacts/latest/<case_id>/lexer.diff.txt`（只有不一致时才有）
- `test/artifacts/latest/<case_id>/lexer.stdout.txt`
- `test/artifacts/latest/<case_id>/lexer.stderr.txt`
- `test/artifacts/latest/<case_id>/lexer.exitcode.txt`
- `test/artifacts/latest/<case_id>/lexer.report.json`
- `test/token/<case_id>.txt`

例如：

```bash
python test/testkit/cli.py run lexer test/cases/manual/smoke_return
python test/testkit/cli.py run-all lexer --kind manual
```

### 为什么 lexer 不能 bless

因为 `expect/lexer.txt` 是 Python oracle 生成的派生结果，不是人工维护 baseline。

所以这两个命令会直接报错：

```bash
python test/testkit/cli.py bless lexer test/cases/manual/smoke_return
python test/testkit/cli.py bless-all lexer --kind manual
```

## parser / ir / target：snapshot 工作流

这几个阶段目前仍然沿用 baseline 回归模式：

- `run` / `run-all`：生成 `actual`，有 `expect` 就比较
- `bless` / `bless-all`：先执行阶段，再把当前 `actual` 提升为 `expect`

例如：

```bash
python test/testkit/cli.py run parser test/cases/manual/smoke_return
python test/testkit/cli.py bless parser test/cases/manual/smoke_return
```

对 snapshot stages：

- `bless`：更新单个 case 的 baseline
- `bless-all`：批量更新 baseline
- 如果阶段运行报错，会跳过该 case 并在汇总里记为 `ERROR`

## run-all 扫描范围

`run-all` 当前会扫描：

- `test/cases/manual/`
- `test/cases/generated/`

也可以通过 `--kind manual` 或 `--kind generated` 限定范围。

例如：

```bash
python test/testkit/cli.py run-all lexer --kind manual
python test/testkit/cli.py run-all parser --kind generated
```

## Web UI

可以直接启动一个本地 Web 页面来操作 testkit：

```bash
python test/testkit/cli.py web --port 8000
```

然后打开：

- `http://127.0.0.1:8000/?stage=lexer`

当前 UI 支持：

- 首页查看 case 列表、tags、当前 stage 的状态与说明
- 首页直接 `Generate Cases`
- `lexer` 首页和详情页支持：
  - `Generate Expected`
  - `Run Java`
  - `Compare`
  - `Delete Expected`
  - `Delete Actual`
  - `Delete Case`（仅 generated cases）
- `lexer` 首页支持批量：
  - `Generate Expected All`
  - `Run Java All`
  - `Compare All`
- 其他阶段页面查看 `input / expect / actual / diff / stdout / stderr`
- `parser / ir / target` 继续支持 `Run` / `Run All`

说明：

- Web UI 不再提供 bless / bless-all
- generated case 支持整目录删除；manual case 不支持整 case 删除
- `Delete Actual` 会连同该 stage 的 `diff / stdout / stderr / exitcode / report` 一起清理

## 当前状态

- `lexer`：Python expected + Java actual + compare 的真实对拍流程
- `parser`：stub
- `ir`：stub
- `target`：stub

目前这套框架已经支持在 Web UI 里把 lexer 拆成“生成 expected、运行 Java、再 compare”的操作流，而 `parser / ir / target` 仍然沿用原来的 snapshot 运行方式。
