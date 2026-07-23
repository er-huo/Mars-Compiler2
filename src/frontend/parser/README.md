# SysY 语法分析规范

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
2. 构建 AST（抽象语法树）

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

# 5. 备注

1. 并没有考虑错误处理，默认程序全部正确
2. 在处理 stmt 的过程中，采取了回溯的算法，即先读一个 `Exp`，然后再看当前符号是不是 `=`。但是当前回溯不支持嵌套结构，需要注意。