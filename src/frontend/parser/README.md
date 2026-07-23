# SysY 语法分析

## 1. 目的与适用范围

本规范适用于：

- `SysY2022` 作为正式语法基线
- 当前项目的 `TokenStream` 输入接口
- 当前项目的词法 token 设计（`name + type + lineId`）
- 第一版编译器的 `Parser -> AST` 输出约定

---

## 2. 语法分析阶段的职责边界

语法分析阶段的目标是：

1. 从 `TokenStream` 中按文法识别程序结构
2. 构建 CST（具体语法树）

---

## 3. 文法规范

现在并不考虑输入中出现词法错误，对应文法修改如下：

```ebnf
CompUnit      -> { Decl | FuncDef }
Decl          -> ConstDecl | VarDecl

ConstDecl     -> 'const' BType ConstDef { ',' ConstDef } ';'
VarDecl       -> BType VarDef { ',' VarDef } ';'
BType         -> 'int' | 'float'

ConstDef      -> Ident { '[' ConstExp ']' } '=' ConstInitVal
VarDef        -> Ident { '[' ConstExp ']' }
               | Ident { '[' ConstExp ']' } '=' InitVal

ConstInitVal  -> ConstExp
               | '{' [ ConstInitVal { ',' ConstInitVal } ] '}'
InitVal       -> Exp
               | '{' [ InitVal { ',' InitVal } ] '}'

FuncDef       -> FuncType Ident '(' [ FuncFParams ] ')' Block
FuncType      -> 'void' | 'int' | 'float'
FuncFParams   -> FuncFParam { ',' FuncFParam }
FuncFParam    -> BType Ident [ '[' ']' { '[' Exp ']' } ]

Block         -> '{' { BlockItem } '}'
BlockItem     -> Decl | Stmt

Stmt          -> LVal '=' Exp ';'
               | [ Exp ] ';'
               | Block
               | 'if' '(' Cond ')' Stmt [ 'else' Stmt ]
               | 'while' '(' Cond ')' Stmt
               | 'break' ';'
               | 'continue' ';'
               | 'return' [ Exp ] ';'

Exp           -> AddExp
Cond          -> LOrExp
ConstExp      -> AddExp

LVal          -> Ident { '[' Exp ']' }
PrimaryExp    -> '(' Exp ')' | LVal | ValueConst 

UnaryExp      -> { UnaryOp } UnaryExp2
UnaryExp2     -> PrimaryExp
               | Ident '(' [ FuncRParams ] ')'
UnaryOp       -> '+' | '-' | '!'
FuncRParams   -> Exp { ',' Exp }

MulExp        -> UnaryExp { ('*' | '/' | '%') UnaryExp }
AddExp        -> MulExp { ('+' | '-') MulExp }
RelExp        -> AddExp { ('<' | '>' | '<=' | '>=') AddExp }
EqExp         -> RelExp { ('==' | '!=') RelExp }
LAndExp       -> EqExp { '&&' EqExp }
LOrExp        -> LAndExp { '||' LAndExp }
```

在实现过程中，类名将严格按照文法进行设计。

---

# 4. 输出规范

1. 遇到非叶子节点输出 `<Type>`
2. 遇到叶子节点 TokenNode 则输出对应的 token 信息

---

# 5. 代码逻辑与模块

## 5.1 整体思路

采用**递归下降**：每个文法非终结符对应一个继承 `Node` 的类，类的 `parse()`
方法就是该产生式的实现。解析出的树是**具体语法树（CST）**，节点结构 1:1 对应文法。

驱动入口 `parser/Parser.java`：把 `TokenStream` 注入 `Node`（静态共享），
再调用根节点 `CompUnit.parse()` 递归建树，最终通过 `getCompUnit()` 交给中端。

## 5.2 核心基类 `ast/Node.java`

所有节点的父类，是整套递归下降的骨架：

- `components : ArrayList<Node>`：有序孩子列表，按解析顺序存放子节点与 `TokenNode`。
- `tokenStream`：**静态**字段，全体节点共享同一个 token 流游标。
- `parse()`：抽象方法，各节点实现自己的产生式。
- `addComponent(node)`：**先 `node.parse()` 再加入 components**——递归下降的关键，
  调用即消费 token 并向下建树。
- `curTokenMatch(type)`：判断当前 token 类型，用于分支决策。
- `toString()`：递归拼接子节点输出，非叶子节点追加 `<Type>`（对接 §4 输出规范）。

## 5.3 模块划分（`ast/` 目录）

| 子包 | 职责 | 主要节点 |
|------|------|----------|
| `ast/`（根） | 编译单元 | `CompUnit`、`Node` |
| `ast/decl/value/` | 变量/常量声明 | `Decl`、`ConstDecl`、`VarDecl`、`ConstDef`、`VarDef`、`ConstInitVal`、`InitVal`、`BType` |
| `ast/decl/func/` | 函数定义与参数 | `FuncDef`、`FuncType`、`FuncFParams`、`FuncFParam`、`FuncRParams` |
| `ast/block/` | 语句块与语句 | `Block`、`BlockItem`、`Stmt` |
| `ast/exp/` | 表达式（按优先级分层） | `Exp`/`Cond`/`ConstExp`、`LOrExp`→`LAndExp`→`EqExp`→`RelExp`→`AddExp`→`MulExp`→`UnaryExp`→`UnaryExp2`→`PrimaryExp`、`LVal`、`UnaryOp` |
| `ast/token/` | 叶子 token | `TokenNode`（叶子基类）、`Ident`、`ValueConst` |

## 5.4 关键分支决策（前瞻）

递归下降靠**前瞻当前/后续 token** 消除产生式二义：

- `CompUnit`：`peek(2) == '('` → `FuncDef`，否则 `Decl`（变量名后是 `[`/`=`/`,`/`;`，函数名后是 `(`）。
- `UnaryExp2`：`Ident` 且 `peek(1) == '('` → 函数调用，否则 `PrimaryExp`（LVal/常量）。
- `BlockItem`：当前是 `const`/`int`/`float` → `Decl`，否则 `Stmt`。
- `Stmt`：先按首 token 分派（`if`/`while`/`return`/`{`/`;` 等）；剩余情况用
  `isExp()` **试探性解析**区分「`LVal = Exp;`」与「`Exp;`」。

## 5.5 表达式优先级

二元运算按文法从低到高分层（`LOrExp` 最低 … `MulExp` 最高），每层用
`operand { op operand }` 的 `while` 循环实现**左结合**。层层调用天然形成正确的
运算优先级与结合性，无需额外的优先级表。

---

# 6. 备注

1. 并没有考虑错误处理，默认程序全部正确
2. 在处理 stmt 的过程中，采取了回溯的算法，即先读一个 `Exp`，然后再看当前符号是不是 `=`。但是当前回溯不支持嵌套结构，需要注意。