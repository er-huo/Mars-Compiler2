# RISC-V 指令清单

后端生成的所有 RISC-V 汇编指令与说明。目标平台 RV64GC。

## 整数算术 / 逻辑

| 指令 | 说明 |
|------|------|
| `add rd, rs1, rs2` | 64 位加 |
| `addw rd, rs1, rs2` | 32 位加，符号扩展（int 加法） |
| `sub / subw` | 减 |
| `mul / mulw` | 乘 |
| `div / divw` | 有符号除 |
| `rem / remw` | 有符号取余 |
| `sll / sllw` | 逻辑左移 |
| `srl` | 逻辑右移 |
| `sra` | 算术右移 |
| `and / or / xor` | 按位与 / 或 / 异或 |
| `addi rd, rs1, imm` | 加立即数（64 位） |
| `addiw rd, rs1, imm` | 加立即数（32 位，符号扩展）——常量加减的指令选择用它 |
| `slli / srli / srai` | 移位立即数（64 位）——**地址缩放用这一组** |
| `slliw / srliw / sraiw` | 移位立即数（32 位，符号扩展）——**i32 算术用这一组** |
| `andi / ori / xori` | 按位立即数 |
| `slt rd, rs1, rs2` | rs1 < rs2 置 1 |
| `slti rd, rs1, imm` | rs1 < 立即数 置 1 |

## 整数一元

| 指令 | 说明 |
|------|------|
| `seqz rd, rs` | rs == 0 置 1 |
| `snez rd, rs` | rs != 0 置 1 |
| `neg rd, rs` | 取负 |
| `negw rd, rs` | 32 位取负 |
| `not rd, rs` | 按位取反 |
| `sext.w rd, rs` | 32 位符号扩展到 64 位 |

## 访存

| 指令 | 说明 |
|------|------|
| `lw rd, off(base)` | 加载 32 位，符号扩展 |
| `sw rd, off(base)` | 存 32 位 |
| `ld rd, off(base)` | 加载 64 位 |
| `sd rd, off(base)` | 存 64 位 |

## 控制流

| 指令 | 说明 |
|------|------|
| `beqz rs, label` | rs == 0 跳转 |
| `bnez rs, label` | rs != 0 跳转 |
| `beq / bne rs1, rs2, label` | 两寄存器相等 / 不等跳转（比较-分支融合） |
| `blt / bge rs1, rs2, label` | 两寄存器**有符号**小于 / 大于等于跳转（比较-分支融合） |
| `j label` | 无条件跳转 |
| `call label` | 函数调用 |
| `ret` | 函数返回 |

## 浮点算术

| 指令 | 说明 |
|------|------|
| `fadd.s fd, fs1, fs2` | 单精度加 |
| `fsub.s fd, fs1, fs2` | 单精度减 |
| `fmul.s fd, fs1, fs2` | 单精度乘 |
| `fdiv.s fd, fs1, fs2` | 单精度除 |

## 浮点比较（结果落整数寄存器）

| 指令 | 说明 |
|------|------|
| `feq.s rd, fs1, fs2` | 相等置 1 |
| `flt.s rd, fs1, fs2` | fs1 < fs2 置 1 |
| `fle.s rd, fs1, fs2` | fs1 <= fs2 置 1 |

## 浮点访存

| 指令 | 说明 |
|------|------|
| `flw fd, off(base)` | 加载单精度浮点 |
| `fsw fd, off(base)` | 存单精度浮点 |

## 浮点数据搬运

| 指令 | 说明 |
|------|------|
| `fmv.w.x fd, rs` | 整数寄存器位模式搬到浮点寄存器 |
| `fmv.x.w rd, fs` | 浮点寄存器位模式搬到整数寄存器 |
| `fmv.s fd, fs` | 浮点寄存器间拷贝 |

## 浮点↔整数转换

| 指令 | 说明 |
|------|------|
| `fcvt.s.w fd, rs` | int → 单精度浮点 |
| `fcvt.w.s rd, fs, rtz` | 单精度浮点 → int，向零舍入 |

## 加载 / 拷贝

| 指令 | 说明 |
|------|------|
| `li rd, imm` | 加载立即数 |
| `la rd, symbol` | 加载符号地址 |
| `mv rd, rs` | 寄存器拷贝 |

## 汇编器指示符

| 指示符 | 说明 |
|--------|------|
| `.data` | 数据段开始 |
| `.text` | 代码段开始 |
| `.globl main` | 导出 main 符号 |
| `.align 2` | 对齐到 4 字节 |
| `.word value` | 32 位数据 |
| `.string "..."` | 字符串，自动补结尾 \0 |
| `label:` | 标签 |