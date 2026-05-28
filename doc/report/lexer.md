# Token 
## tokenType
我们严格按照 SysY 语言(2022)定义该枚举类。枚举的顺序是 EBNF 范式中各符号首次出现的顺序。为了便于理解，我们简单将枚举类型进行分类。

### 字母
|枚举类型|含义|
|:---|:---|
|CONSTTK|const|
|INTTK|int|
|FLOATTK|float|
|IDENT|标识符|
|VOINDTK|void|
|IFTK|if|
|ELSETK|else|
|WHILETK|while|
|BREAKTK|break|
|CONTINUETK|continue|
|RETURNTK|return|
|INTCONST|整数常量|
|FLOATCONST|浮点数常量|

### 符号
| 枚举类型    | 含义 |
|:--------|:---|
| COMMA   | ,  |
| SEMICN  | ;  |
| LPARENT | (  |
| RPARENT | )  |
| LBRACK  | [  |
| RBRACK  | ]  |
| LBRACE  | {  |
| RBRACE  | }  |

### 运算符
| 枚举类型   | 含义   |
|:-------|:-----|
| ASSIGN | =    |
| PLUS   | +    |
| MINU   | -    |
| NOT    | !    |
| MULT   | *    |
| DIV    | /    |
| MOD    | %    |
| LSS    | <    |
| GRE    | \>   |
| LEQ    | <=   |
| GEQ    | \>=  |
| EQL    | ==   |
| NEQ    | !=   |
| AND    | &&   |
| OR     | \|\| |

### 补充
目前只枚举了明确给出的类型，为了后续便于实现，可能会加入一些新的枚举类型，如：
PRINTFTK, CONSTTK 等。正在开发中~~