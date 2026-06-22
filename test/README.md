# Mars-Compiler Testkit

这是一个独立于 `src/` 的最小测试框架骨架，当前目标是先打通：

- 生成 SysY 样例
- 运行分阶段 checker
- 保存 actual 产物
- 显式 bless 为 expected
- 后续做回归比较

## 目录约定

- `cases/manual/<case_id>/`：手写样例
- `cases/generated/<case_id>/`：自动生成样例
- `artifacts/latest/<case_id>/`：最近一次运行产物

每个 case 至少包含：

- `input.sy`
- `meta.json`
- `expect/`

## 命令

```bash
python test/testkit/cli.py gen --count 3 --seed 42
python test/testkit/cli.py run lexer test/cases/manual/smoke_return
python test/testkit/cli.py bless lexer test/cases/manual/smoke_return
```

## 当前状态

- `lexer`：提供一个最小可运行的文本化 token checker
- `parser`：stub
- `ir`：stub
- `target`：stub

目前这套框架不依赖 Java 编译器真实中间产物，先用于固定 case 结构和回归工作流。
