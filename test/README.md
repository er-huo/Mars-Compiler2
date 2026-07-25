# 测试框架（IR 快照回归）

`opt/zyc` 本地无 RISC-V 工具链（无 qemu/交叉 gcc），无法执行对拍/度量性能。
本框架做 **IR 文本快照回归**：抓“改动是否意外改变了编译器产出的 IR”，作为每步优化的正确性第一道网。

## 用法

```bash
python test/run.py bless [用例名...]   # 生成/更新 IR 基线快照，写到 test/cases/<用例>/expect/ir.txt
python test/run.py test  [用例名...]   # 跑编译器产出 IR，与基线逐字对比，FAIL 打印 diff
python test/run.py build                # 仅用 JDK24 重新编译编译器
# 不带用例名 = 全部用例
```

> Windows 控制台若中文乱码，加 `PYTHONIOENCODING=utf-8` 前缀。

## 工作流

1. 改代码前：`python test/run.py test` 应全 PASS（基线是上一个已确认状态）。
2. 改代码后：
   - **不该改输出的改动**（地基类）：`test` 必须仍全 PASS，否则说明动错了。
   - **预期改输出的改动**（alloca 提升/mem2reg 等）：`test` 会 FAIL 并打印 diff → **人工 review diff 确认语义等价** → `python test/run.py bless` 更新基线。

## 结构

```
test/
  run.py                     # 框架主脚本
  cases/<用例>/
    input.sy                 # 源程序（官方功能用例节选）
    input.in                 # 运行输入（部分用例有，本地不执行，留作将来对拍）
    expected.out             # 官方期望输出（本地不执行，留作将来对拍）
    expect/ir.txt            # ★ IR 基线快照（提交进 git，回归基准）
  ir/ ast/ target/           # 编译器 -test dump 的中间产物（gitignore，非源）
```

## 用例来源

节选自 `doc/materials/2026初赛RISCV赛道功能用例.zip`，覆盖核心场景：
标量定义(01)、乘法(15)、while(26)、break(29)、短路求值(50)、作用域(52)、
排序(55)、汉诺塔递归(72)、嵌套循环(94)、float(95)。

需要更多场景时，从官方 zip 再抽取解压到 `test/cases/<用例>/input.sy`，`bless` 建基线即可。

## 说明

- 编译器用 **JDK24**（`corretto-24.0.2`）编译，与 IDEA 一致；命令行 JDK17 编不过（源码用了新语法）。
- `expected.out` / `input.in` 是官方标准答案，**本地无法执行验证**，保留供将来配工具链或提交平台对拍。
- 当前只做 ir 阶段快照。后端寄存器分配落地后，可仿此对 target(.s) 阶段加快照。