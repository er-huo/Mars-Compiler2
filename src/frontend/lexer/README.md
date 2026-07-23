# SysY 词法分析

## 1. 目的与适用范围
本规范适用于：
- `SysY2022` 基线语言
- 当前项目中采用的 `name + type + lineId` token 数据结构
- 后续 `Parser`、`Sema`、调试输出、单元测试所依赖的统一词法约定

---

## 2. Token 数据结构

### 2.1 字段定义

| 字段名 | 类型 | 含义 |
|---|---|---|
| `name` | `string` | token 对应的原始词素文本 |
| `type` | `TokenType` | token 类型 |
| `lineId` | `int` | token 起始位置所在行号 |

### 2.2 约束

1. `lineId` 必须从 **1** 开始计数。
2. `name` 必须保留源码中的原始文本，不做语义层重写。
3. 数字字面量的正负号不属于字面量本体；例如 `-123` 必须拆为：
    - `name="-", type=MINUS`
    - `name="123", type=INTCONST`

---

## 3 TokenType 对照表

| `name` 示例  | `type`         | 说明       |
|------------|----------------|----------|
| `const`    | `CONSTTK`      | 关键字      |
| `int`      | `INTTK`        | 关键字      |
| `float`    | `FLOATTK`      | 关键字      |
| `void`     | `VOIDTK`       | 关键字      |
| `if`       | `IFTK`         | 关键字      |
| `else`     | `ELSETK`       | 关键字      |
| `while`    | `WHILETK`      | 关键字      |
| `break`    | `BREAKTK`      | 关键字      |
| `continue` | `CONTINUETK`   | 关键字      |
| `return`   | `RETURNTK`     | 关键字      |
| `main`     | `IDENT`       | 标识符      |
| `123`      | `INTCONST`     | 整数常量     |
| `0x10`     | `INTCONST`     | 十六进制整数常量 |
| `1.25`     | `FLOATCONST`   | 十进制浮点常量  |
| `0x1.fp+3` | `FLOATCONST`   | 十六进制浮点常量 |
| `"hello"`  | `STRINGCONST`  | 字符串常量    |
| `=`        | `ASSIGN`       | 赋值符      |
| `+`        | `PLUS`         | 加号       |
| `-`        | `MINUS`        | 减号       |
| `*`        | `MUL`          | 乘号       |
| `/`        | `DIV`          | 除号       |
| `%`        | `MOD`          | 取模       |
| `==`       | `EQ`           | 相等比较     |
| `!=`       | `NE`           | 不等比较     |
| `<`        | `LT`           | 小于       |
| `>`        | `GT`           | 大于       |
| `<=`       | `LE`           | 小于等于     |
| `>=`       | `GE`           | 大于等于     |
| `!`        | `NOT`          | 逻辑非      |
| `&&`       | `LAND`         | 逻辑与      |
| `\|\|`     | `LOR`          | 逻辑或      |
| `(`        | `LPARENT`      | 左圆括号     |
| `)`        | `RPARENT`      | 右圆括号     |
| `{`        | `LBRACE`       | 左花括号     |
| `}`        | `RBRACE`       | 右花括号     |
| `[`        | `LBRACKET`     | 左方括号     |
| `]`        | `RBRACKET`     | 右方括号     |
| `,`        | `COMMA`        | 逗号       |
| `;`        | `SEMICN`       | 分号       |
---

## 4. 标识符与关键字规则

### 4.1 标识符文法

```ebnf
Ident      -> IdentStart { IdentStart | Digit }
IdentStart -> '_' | Letter
Letter     -> 'A'..'Z' | 'a'..'z'
Digit      -> '0'..'9'
```

### 4.2 约束

1. 标识符首字符必须是字母或下划线 `_`。
2. 标识符后续字符可以是字母、下划线、数字。
3. 关键字优先级高于普通标识符；即先按标识符扫描，再查关键字表决定 `type`。

### 4.3 示例

| 源文本 | 结果 |
|---|---|
| `abc` | `IDENT` |
| `_x` | `IDENT` |
| `while` | `WHILE` |
| `1abc` | 非法 |

---

## 5. 空白与注释规则

## 5.1 空白字符

下列字符应作为空白跳过：

- 空格 `' '`
- 制表符 `\t`
- 回车 `\r`
- 换行 `\n`

### 5.1.1 行号更新规则

- 遇到换行 `\n` 时，`lineId` 必须加 1。
- token 的 `lineId` 必须记录该 token **起始位置**所在的行号。

---

## 5.2 注释

### 5.2.1 单行注释

```text
// ... 到行末
```

### 5.2.2 多行注释

```text
/* ... */
```

### 5.2.3 约束

1. 注释内容不生成 token。
2. 多行注释中的换行必须参与 `lineId` 更新。

---

## 6. 整数常量规则

## 6.1 文法

```ebnf
IntConst           -> DecimalConst | OctalConst | HexadecimalConst
DecimalConst       -> NonZeroDigit { Digit }
OctalConst         -> '0' { OctalDigit }
HexadecimalConst   -> HexadecimalPrefix HexadecimalDigit { HexadecimalDigit }
HexadecimalPrefix  -> '0x' | '0X'
NonZeroDigit       -> '1'..'9'
OctalDigit         -> '0'..'7'
HexadecimalDigit   -> Digit | 'a'..'f' | 'A'..'F'
```

## 6.2 分类规则

### 6.2.1 十进制整数

示例：

```text
1
12
123456
```

### 6.2.2 八进制整数

示例：

```text
0
07
0123
```

### 6.2.3 十六进制整数

示例：

```text
0x1
0X10
0xff
0xABC
```

## 7. 浮点常量规则

## 7.1 文法

```ebnf
FloatConst            -> DecimalFloatConst | HexFloatConst
DecimalFloatConst     -> FractionalConst [ ExponentPart ]
                       | DigitSequence ExponentPart
FractionalConst       -> DigitSequence '.' [ DigitSequence ]
                       | '.' DigitSequence
ExponentPart          -> ('e' | 'E') [ Sign ] DigitSequence
HexFloatConst         -> HexadecimalPrefix HexFractionalConst BinaryExponentPart
                       | HexadecimalPrefix HexDigitSequence BinaryExponentPart
HexFractionalConst    -> HexDigitSequence '.' [ HexDigitSequence ]
                       | '.' HexDigitSequence
BinaryExponentPart    -> ('p' | 'P') [ Sign ] DigitSequence
```

## 7.2 分类规则

### 7.2.1 十进制浮点数

```text
1.0
.5
1.
1e3
1E3
1.25e-2
3.e+7
```

### 7.2.2 十六进制浮点数

```text
0x1.fp+3
0x1.0p-1
0x10p4
```
---

## 8. 最终返回值
词法分析最终会返回一个 TokenStream 类，里面按输入顺序记录了所有解析出来的 tokens。

TokenStream 向外部提供了 `curToken()`, `peek(int offset)`, `nextToken()` 方法，方便语义分析进行调用。同时调用 toString() 方法可以进行调试，输出格式为 `<name> <type> <lineId>`。

----

## 9. 备注
1. 我们只做词法分析，".5" 这种字符串在词法分析阶段也并不知道它的值。
2. 在对常量进行词法分析时的判断较为简略，如果其是数字，字母，“.”其中之一就加入常量字符串。在遇到对应的 "e", "p" 之后再判断有没有加减号。
3. 在字符串常量中似乎只会出现普通字符和格式字符，似乎并没有**转义字符**，我们并**没有考虑**转义字符的情况。
4. 尚未增加错误处理功能。
5. 没有考虑 /r 换行。