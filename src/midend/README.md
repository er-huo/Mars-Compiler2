# 中间代码（LLVM IR）生成文档

本文档描述本编译器**中端（MidEnd）**的设计与实现。中端接收前端产出的
AST（`CompUnit`），遍历生成类 LLVM IR，交给后端（RISC-V）处理。

- 源码根目录：`src/midend/`
- 目标 IR：LLVM 文本 IR 子集（SysY2022 所需）
- 入口：`midend.MidEnd.work()` → `Visitor.visit(compUnit)`

> ⚠️ 本文档只讲 **IR 本身与 AST→IR 的翻译**。建好的 IR 随后会经过一条 `-O1` 优化流水线
> （mem2reg → SCCP → GVN → 函数内联 → 循环优化 → DCE），那部分见 **`src/pass/README.md`**。

---

## 目录

1. [整体架构与数据流](#1-整体架构与数据流)
2. [类型系统 type](#2-类型系统-type)
3. [值体系 IrValue](#3-值体系-irvalue)
4. [常量 constant](#4-常量-constant)
5. [程序框架 frame（Module/Function/Block/Argument）](#5-程序框架-frame)
6. [指令 instr](#6-指令-instr)
7. [全局对象 global](#7-全局对象-global)
8. [构建器 IrBuilder 与命名 NameAllocator](#8-构建器-irbuilder-与命名-nameallocator)
9. [符号表 symbol](#9-符号表-symbol)
10. [访问器 visitor（AST → IR 的翻译）](#10-访问器-visitor)
11. [运行时库 LibFunction](#11-运行时库-libfunction)
12. [端到端示例](#12-端到端示例)

---

## 1. 整体架构与数据流

```
前端 AST (CompUnit)
      │
      ▼
  Visitor.visit
      │  LibFunction.registerAll()   ← 先注册运行时库
      │  遍历顶层 Decl / FuncDef
      ├── DeclVisitor   （全局常量/变量）
      └── FuncVisitor   （函数定义）
             ├── BlockVisitor   （语句块）
             │      ├── DeclVisitor    （局部声明）
             │      └── StmtVisitor    （语句）
             │             └── ExpVisitor / ExpComputer （表达式）
             ▼
        IrBuilder （持有 IrModule，产出所有 IR 对象）
             ▼
        IrModule.toString()  →  文本 IR
```

- **两类表达式处理器**：
  - `ExpComputer`：**编译期常量折叠**，返回 `IrConstant`（用于数组维度、
    const 初值、全局初值）。
  - `ExpVisitor`：**运行期求值**，生成指令并返回 `IrValue`。
- **IrBuilder 是全局静态状态中枢**：持有 `IrModule`、`curFunction`、
  `curBlock`，以及 `break`/`continue` 目标块栈。所有 IR 对象都经它创建并
  自动挂到当前块/函数/模块。

---

## 2. 类型系统 type

目录 `src/midend/llvm/type/`。抽象基类 `IrType` 提供类型查询与 `zero()`。

### 2.1 IrType（抽象基类）

```java
public abstract class IrType {
    boolean isArray()   // 默认 false
    boolean isInt()     // 默认 false
    boolean isFloat()   // 默认 false
    boolean isPointer() // 默认 false
    static IrType computeResultType(IrType lhs, IrType rhs)  // 二元运算结果类型
    abstract IrConstant zero()   // 该类型的零值常量
}
```

`computeResultType`：float 优先级最高（float ⊕ int → float），用于二元运算
两操作数的隐式提升目标。

### 2.2 基本类型 basic

| 类 | IR 文本 | zero() | 说明 |
|----|---------|--------|------|
| `IrIntType` | `i32` | `IrIntValue(0)` | 整型 |
| `IrFloatType` | `float` | `IrFloatValue(0)` | 单精度浮点 |
| `IrBoolType` | `i1` | `IrIntValue(0)` | 比较结果类型（见注） |
| `IrByteType` | `i8` | `IrIntValue(0)` | 字符/字符串元素（putf 用） |
| `IrVoidType` | `void` | `null` | 无返回值 |

> **注**：`IrBoolType.zero()` 返回的是 `i32 0`（`IrIntValue`），用于一元
> `-`/`!` 作用在比较结果（i1）上时提供零值操作数。是刻意的实现取舍。

### 2.3 派生类型 derived

- `IrArrayType`：`[len x elementType]`，支持多维（元素类型可为数组）。
  `zero()` 递归产生全零 `IrArrayValue`。
- `IrPointerType`：`referenceType*`。

### 2.4 工厂

- `BasicTypeFactory`：基本类型**单例**（全局唯一实例，可用 `==` 比较）。
- `DerivedTypeFactory`：数组/指针类型**带缓存**（`HashMap`，同构类型复用同
  一对象，保证指针类型可用 `==` 判等）。
- `IrTypeFactory`：对外统一门面，转调上述两个工厂。

---

## 3. 值体系 IrValue

`src/midend/llvm/IrValue.java`。IR 世界里一切"可被引用的东西"的基类。

```java
public class IrValue {
    protected IrType type;   // 该值的类型
    protected String name;   // IR 中的名字（如 %l3、@g0、@getint）
    ArrayList<Use> uses;     // use-def 链：谁在"用"我
}
```

**use-def 链**（供 `-O1` 优化 pass 做替换/删除，`-O0` 不触及）：
- `IrValue.uses`：本值被哪些 `Use` 引用（谁用我）。
- `User extends IrValue`：有返回值可被引用、同时也引用别人的对象（指令等），
  持 `operands`（我用了谁）。`setOperand/replaceOperand/dropAllOperands` 变更 operand 时
  **同步维护双向 use-def**，不留悬挂引用。
- `IrValue.replaceAllUsesWith(v)`：把本值的所有使用重定向到 `v`（mem2reg 把 load
  替换为 SSA 值的核心）。
- `IrInstruction.removeFromBlock()`：链表摘除 + `dropAllOperands()`，安全删指令。
- 详见 `docs/foundation.md`。

继承树：

```
IrValue
├── IrConstant            常量（编译期已知）
│    ├── IrIntValue / IrFloatValue / IrBoolValue   ← 按值单例，见下
│    └── IrArrayValue
├── IrArgument            函数形参
├── IrBlock               基本块
├── IrFunction            函数
├── IrInstruction         指令（有返回值的指令名即结果 SSA 名）
│    └── （各类具体指令）
├── IrGlobalValue         全局变量
├── IrGlobalString        全局字符串常量
└── VarInitializer        局部数组初始化的中间聚合体（辅助，不直接产出 IR）
```

### 基本类型常量按值单例

`IrIntValue` / `IrFloatValue` / `IrBoolValue` 的构造器是 **private**，
只能走 `of(...)` 工厂；同一个数值在整个模块里**只有一个对象**。

**为什么这条是不变式而不是优化**：IR 里到处用 `==` 判断「两个值是不是同一个值」——
SSA 值本来就该按对象身份判等。若常量不单例，`phi [0, %a], [0, %b]` 的两个 `0`
是两个对象，一切按身份判等的地方都会**静默失效**：`PhiSimplify` 漏消平凡 Phi、
`GVN` 漏合并公共子表达式……这个坑在本项目里出现过两次
（见 `doc/plan/stage3-midend-cleanup.md`）。与其要求每个使用点都记得「常量要按值比」，
不如从根上让「同值即同对象」，并用 private 构造器把它变成**编译期强制**的。

共享是安全的，三条理由：
1. 常量**不可变**（字段 final，无 setter）；
2. 常量不会成为 `replaceAllUsesWith` 的接收者（只会当替换值）；
3. 后端 `Translator.operand` 对常量是**每次就地物化**（不进 `valueReg` 缓存），
   因此不存在「一个常量寄存器被跨块复用」的支配性问题。

⚠️ 浮点缓存键用 `floatToRawIntBits` 而非 `float`：`+0.0f` 与 `-0.0f` 位模式不同，
必须是两个常量；不同载荷的 NaN 同理。

**命名约定**（由 `NameAllocator` 分配）：
- `%l<n>` 局部值（指令结果、alloca、参数落地地址）
- `@g<n>` 全局变量
- `@s<n>` 全局字符串
- `@f<n>` 用户函数（`main` 与库函数保留原名）
- `b<n>` 基本块

---

## 4. 常量 constant

目录 `src/midend/llvm/constant/`。用于编译期已知的值。

### 4.1 IrConstant（基类 + 常量算术工具）

`IrConstant` 既是基类，也提供**编译期常量折叠**的静态工具：

- `computeBinary(op, lhs, rhs)`：常量二元运算，任一为 float 则按 float 运算，
  否则按 int（含 `%` → `SREM`）。
- `computeUnary(op, value)`：常量一元运算（`+ - !`）。
- `toIntValue / toFloatValue`：常量的 int/float 互转（隐式类型转换）。
- `getIntValue / getFloatValue`：取原始数值。

### 4.2 基本常量

- `IrIntValue`：`i32 <value>`，持有 `int value`。
- `IrFloatValue`：`float <value>`，持有 `float value`。

### 4.3 数组常量 IrArrayValue

表示编译期已知的（可多维）数组初值。核心方法：

- `addBasicValue(c)`：按"扁平填充"语义把标量填入当前最深未满的子数组；
  自动根据元素类型 int/float 转换。
- `addElementValue(c)`：把一个（子数组）整体作为一个元素追加，并标记其
  `isEnd`（用于处理显式 `{...}` 嵌套边界）。
- `fillWithZero()`：不足部分补零（SysY 部分初始化语义）。
- `getBasicValue(index)`：按下标队列递归取值（供常量 LVal 求值用）。
- `toString()`：输出 `[len x T] [elem0, elem1, ...]`。

> `isEnd` 标志用于区分"扁平初值流填充到当前子数组是否已满"，从而正确处理
> `{{1,2},{3}}` 这类混合嵌套/扁平的初始化列表。

---

## 5. 程序框架 frame

目录 `src/midend/llvm/frame/`。

### 5.1 IrModule

编译单元顶层容器。持有三张有序表并按序输出：

```java
ArrayList<IrGlobalString> globalStrings;  // 先输出
ArrayList<IrGlobalValue>  globalValues;   // 再输出
ArrayList<IrFunction>     functions;      // 最后输出
```

`toString()` 顺序：**字符串常量 → 全局变量 → 所有函数**。

### 5.2 IrFunction

表示函数（用户定义或库声明）。

```java
ArrayList<IrArgument> arguments;
ArrayList<IrBlock>    blocks;
boolean isLibrary;   // true → 输出 declare（无函数体）
boolean isVarArg;    // true → 变参（putf）
```

- **用户函数**：`define dso_local <ret> @name(<arg 列表>) { <blocks> }`。
- **库函数**（`isLibrary`）：`declare <ret> @name(<类型列表>)`，只输出参数
  类型不输出参数名；`isVarArg` 时追加 `...`。
- `getSignature()`：返回 `<ret> (<类型列表>[, ...])`，供变参 `call` 使用。
- `fixLastStmtIsReturn()`：void 函数若末块无 `ret`，补 `ret void`（委托给
  最后一个块）。

### 5.3 IrBlock

基本块，指令以**双向链表**组织（`head`/`tail`/`prev`/`next` + `size`），
增删指令 O(1)，便于优化 pass 变换。

- 类型为 `void`，名字形如 `b0`。
- 指令增删：`addInstr`（挂尾）/`linkAtHead`（挂头）/`insertAfterLastAlloca`
  （挂到已有 alloca 序列之后，保证多个 alloca 保持声明序聚在块首）/`removeInstr`（摘链）。
- 遍历：`getFirst`/`getLast`；`getInstructions()` 快照成 `ArrayList` 供安全遍历删改。
- **CFG 边即时计算**（不存储，随 IR 变化自动更新，依赖 use-def 链）：
  `getSuccessors()` 看末指令（`br`→真/假块，`jump`→目标块，`ret`→空）；
  `getPredecessors()` 遍历本块 `getUses()`——块作为跳转 operand 被引用，使用者所在块即前驱。
- `fixLastStmtIsReturn()`：若末指令不是 `RetInst`，追加 `ret void`。
- `toString()`：`<name>:\n\t<instr>\n...`。

> **控制流清理**：IR 生成期仍保留"空块/不可达块不清理、终结指令后可能追加冗余指令"
> 的简化；这些由 **`-O1` 的 `CfgNormalize` pass**（`pass/transform/`）统一规范化
> ——先截断终结指令后的死指令、再删不可达块。详见 `docs/foundation.md`。
> `-O0` 直通保留简化形态。

### 5.4 IrArgument

函数形参，`toString()` 为 `<type> <name>`（用于 define 的参数列表）。

---

## 6. 指令 instr

目录 `src/midend/llvm/instr/`。基类 `IrInstruction extends IrValue`——
**有返回值的指令，其 `name` 即为结果的 SSA 名**（如 `%l5 = add ...`）。

### 6.1 算术/转换 cal

| 类 | 生成文本 | 结果类型 | 说明 |
|----|----------|---------|------|
| `BinaryOperator` | `%r = add/sub/mul/sdiv/srem i32 a, b`（浮点为 `f*`） | 同 lhs | 依 lhs 是否 float 选整型/浮点操作码 |
| `CmpInst` | `%r = icmp/fcmp <cond> <ty> a, b` | `i1` | cond∈{eq,ne,sgt,sge,slt,sle}；float 用 `fcmp` |
| `ZextInst` | `%r = zext <from> v to <to>` | 目标 | i1 → i32 |
| `SitofpInst` | `%r = sitofp <from> v to <to>` | 目标 | int → float |
| `FptosiInst` | `%r = fptosi <from> v to <to>` | 目标 | float → int |

`BinaryOperator.OpType`：`ADD/SUB/MUL/SDIV/SREM` 与浮点版
`FADD/FSUB/FMUL/FDIV/FREM`。

### 6.2 访存 memory

| 类 | 生成文本 | 结果类型 |
|----|----------|---------|
| `AllocaInst` | `%p = alloca <T>` | `<T>*` |
| `LoadInst` | `%v = load <T>, <T>* p` | 指针的引用类型 |
| `StoreInst` | `store <T> v, <T>* p` | void（无结果名） |
| `GepInst` | `%p = getelementptr inbounds <srcT>, <ptrT> base[, i32 0], <idx>...` | 计算后的指针 |

**GepInst 关键点**——`hasLeadingZero`：
- `true`（数组/普通聚合寻址）：输出前导 `i32 0`，逐层降维计算结果指针类型
  （`generateGepInst`）。
- `false`（指针形参二次寻址，无前导 0）：`generatePtrGepInst`，用于形参
  `int a[]`（IR 里是 `i32*`）的元素寻址。

### 6.3 控制流 branch

| 类 | 生成文本 |
|----|----------|
| `BrInst` | `br i1 <cond>, label %<true>, label %<false>` |
| `JumpInst` | `br label %<target>` |
| `RetInst` | `ret void` 或 `ret <T> <v>` |

### 6.4 其它 other

- `CallInst`：
  - 非 void：`%r = call <ret> @f(<argTy arg>...)`。
  - void：`call <ret> @f(...)`（无结果名）。
  - **变参**（`function.isVarArg()`）：`call <签名> @f(...)`，即
    `call void (i8*, ...) @putf(i8* %s, i32 %x)`。
- `MoveInst`：占位空类，当前未使用（预留）。

---

## 7. 全局对象 global

目录 `src/midend/llvm/global/`。

### 7.1 IrGlobalValue

全局变量。类型是**指向存储类型的指针**（`@g0` 的类型是 `T*`）。

```
@g0 = dso_local global <T> <初始值>
```

初始值由 `IrConstant`（标量或 `IrArrayValue`）给出。

### 7.2 IrGlobalString（putf 格式串）

全局只读字符串常量，供 `putf` 的格式串使用。

- 构造入参是**带引号的源码字面量**（如 `"res=%d\n"`）。
- `unquote`：剥除首尾引号。
- `initString`：一趟扫描，把源码转义序列（两字符 `\n`、`\t`、`\r`、`\b`、
  `\f`、`\0`、`\\`、`\"`）解析为实际字节，再统一编码为 LLVM 字节串
  （可打印且非 `"`/`\` 者原样，其余输出 `\XX` 十六进制）；末尾追加 `\0`。
- `length`：解析后字节数（含结尾 `\0`），决定数组长度。
- 类型：`[length x i8]*`（`getArrayType()` 给出用于打印的 `[length x i8]`）。

```
@s0 = private unnamed_addr constant [8 x i8] c"res=%d\0A\00"
```

---

## 8. 构建器 IrBuilder 与命名 NameAllocator

### 8.1 IrBuilder

`src/midend/llvm/IrBuilder.java`。全静态，是 IR 生成的唯一入口与状态机。

**持有状态**：
```java
static IrModule irModule;         // 唯一模块
static IrFunction curFunction;    // 当前函数
static IrBlock curBlock;          // 当前插入点
static Stack<IrBlock> continueStk; // continue 目标块栈
static Stack<IrBlock> breakStk;    // break 目标块栈
```

**职责**：
- `generateXxx(...)`：new 出对应 IR 对象，自动 `curBlock.addInstr(...)`（指令）
  或挂到 module（函数/全局），返回该对象供调用方引用。
- `setCurBlock`：切换插入点（if/while 翻译时反复切换）。
- `push/pop/getTop ContinueStk / BreakStk`：配合循环翻译，`break`/`continue`
  跳到栈顶目标块（支持嵌套循环）。
- `registerLibFunction`：把库函数直接加入 module（不建块、不动 curFunction，
  区别于 `generateFunc`）。
- `generateGlobalString` / `generateStringGepInst`：字符串常量落地 + 取
  `i8*` 首地址（复用 `GepInst`，带前导 0 + 单个 0 下标）。

**关键方法一览**：`generateGlobalValue / generateArgument / generateFunc /
generateBlock / generateAllocaInst / generateLoadInstr / generateStoreInstr /
generateGepInst / generatePtrGepInst / generateBinaryOperator /
generateCmpInst / generateZext/Sitofp/Fptosi Inst / generateCallInst /
generateBrInst / generateJumpInstr / generateRetInst`。

### 8.2 NameAllocator

`src/midend/llvm/NameAllocator.java`。单例，各类名字独立计数器。

| 方法 | 前缀 | 用途 |
|------|------|------|
| `getLocalName` | `%l` | 局部 SSA 值 |
| `getGlobalName` | `@g` | 全局变量 |
| `getStringName` | `@s` | 全局字符串 |
| `getFuncName` | `@f` | 用户函数（`main` 特判保留原名） |
| `getBlockName` | `b` | 基本块 |

> `getFuncName("main")` 返回 `@main`；其余用户函数返回 `@f<n>`。库函数**不走**
> 此分配器，由 `LibFunction` 直接使用 `@原名`。

---

## 9. 符号表 symbol

目录 `src/midend/symbol/`。负责名字 → IR 对象/常量的映射与作用域管理。

### 9.1 Symbol（符号条目）

```java
class Symbol {
    String    name;     // 源码标识符名
    IrValue   irValue;  // 关联的 IR 对象（地址/函数/全局）
    IrConstant value;   // 编译期常量值（仅 const / 全局有）
}
```

- 两个构造器：`Symbol(name)`（普通变量/函数，无编译期值）、
  `Symbol(name, value)`（const 与全局变量，携带编译期常量）。
- `irValue` 的语义随符号种类不同：
  - **局部变量**：其 `alloca` 结果（一个 `T*` 地址）。
  - **形参**：形参落地后的 `alloca` 地址（见 §10.3）。
  - **全局变量/const**：对应的 `IrGlobalValue`（`T*`）。
  - **函数**：对应的 `IrFunction`。
- `value`（编译期常量）用于常量折叠：`ExpComputer.computeLVal` 读取它，实现
  const 传播与全局初值计算。

### 9.2 SymbolTable（单层作用域）

```java
class SymbolTable {
    SymbolTable father;              // 父作用域
    HashMap<String, Symbol> map;     // 本层名字 → 符号
}
```

一棵**作用域树的单个结点**：本层 `map` + 指向父层的 `father`。`getSymbol` 只查
本层（逐层查找由 Manager 负责）。

### 9.3 SymbolManager（作用域管理器 + 查找）

全静态，维护"当前作用域"与嵌套深度：

```java
static int dep = 0;                          // 0 表示全局作用域
static SymbolTable curSymbolTable;           // 当前作用域
```

| 方法 | 作用 |
|------|------|
| `isGlobal()` | `dep == 0`，用于区分全局/局部声明 |
| `addSymbol(s)` | 加入当前作用域 |
| `getSymbol(name)` | **沿 father 链逐层向上查找**，返回最近可见符号，找不到返回 null |
| `stepIntoChildTable()` | 进入新子作用域（新建表、`dep++`） |
| `backToFather()` | 退出当前作用域（回到父表、`dep--`） |

**作用域进出时机**：
- 函数体：`FuncVisitor.visitFunc` 进入前 `stepIntoChildTable`，结束后
  `backToFather`（形参与函数体局部共享同一层）。
- 语句块 `{ }`（`BLOCK_STMT`）：`StmtVisitor.visitBlockStmt` 进出各一次。
- if/while 的内嵌语句若是块，也各自开一层。

> **设计要点**：符号表在**IR 生成期**动态维护——遍历到哪，作用域就在哪。由于
> 变量名在 IR 里已被替换为 `%l<n>`/`@g<n>`，作用域只在"生成期解析名字"时起
> 作用，生成完毕即不再需要。

---

## 10. 访问器 visitor

目录 `src/midend/visitor/`。把 AST 翻译为 IR 的核心。

### 10.1 Visitor（顶层入口）

```java
Visitor.visit(compUnit):
    LibFunction.registerAll();        // ① 先注册全部运行时库
    for node in compUnit.components:  // ② 顺序处理顶层项
        Decl    → DeclVisitor.visitDecl
        FuncDef → FuncVisitor.visitFunc
```

### 10.2 DeclVisitor（声明）

按"const / 全局变量 / 局部变量"三分支：

- **visitConstDecl**：编译期算出初值（`getInitValue` + `ExpComputer`），
  数组补零，登记 `Symbol(name, value)`，并生成 `IrGlobalValue`。
- **visitGlobalVarDecl**：有初值则编译期求值，否则 `type.zero()`；同样登记
  常量并产出全局变量。
- **visitLocalVarDecl**：`alloca` 出地址登记为符号 `irValue`；有初值时
  `getVarInit`（运行期求值，可含指令）后 `store`。

**类型/维度构造**：
- `getBasicType`：`int`→`i32`，否则 `float`。
- `getDimensions`：各维用 `ExpComputer.computeConstExp` 编译期求出整数。
- `getIrType`：从最内维向外包 `IrArrayType`（`int a[2][3]` →
  `[2 x [3 x i32]]`）。

**初值处理三条路径**：
| 场景 | 方法 | 返回 | 说明 |
|------|------|------|------|
| const / 全局 | `getInitValue` | `IrConstant` | 编译期折叠，数组产 `IrArrayValue` |
| 局部标量 | `getVarInit`（else 分支） | `IrValue` | 运行期求值 + 类型转换 |
| 局部数组 | `getVarInit` + `VarInitializer` | 聚合体 | 见下 |

**VarInitializer**（局部数组初始化辅助，`src/midend/visitor/`）：
镜像 `IrArrayValue` 的填充/补零逻辑，但元素是**运行期 `IrValue`**。

局部数组的初始化按元素个数分两条路（`DeclVisitor.storeValue`）：

| 元素数 | 产出 | 理由 |
|--------|------|------|
| **≤ 32** | `flatten()` 拿到展平后的最终值，**每个元素恰好一条 `store`**（含补零） | 循环每轮除 store 外还有比较/自增/跳转，而且给中端凭空多一个循环去分析（`LICM`/`LSR` 会在上面白做功） |
| **> 32** | `emitZeroLoop` 置零循环 + `storeValue` 写非零初值 | 再大就函数体膨胀得不偿失 |

> ⚠️ 走循环那条路时，被初值覆盖的前缀元素会**被写两遍**（先置零、再写值），
> 因为 `storeValue` 只跳过零字面量、不跳过"已被循环置过零"的位置。
> 这是已知的、仅存在于大数组路径上的冗余。

### 10.3 FuncVisitor（函数定义）

```
visitFunc(funcDef):
    确定返回类型 getFuncType (int/float/void)
    登记函数符号 Symbol(name) 到【父作用域】
    stepIntoChildTable()                    ← 进入函数作用域
    IrBuilder.generateFunc(type, name)      ← 建函数 + 首块
    getArguments(...)  设置形参
    symbol.setIrValue(function)
    BlockVisitor.visitBlock(body)
    function.fixLastStmtIsReturn()          ← void 补 ret
    backToFather()
```

**形参落地**（`getArguments`，关键约定）：每个形参
1. 计算形参类型（数组形参 `int a[]` → 首维退化为指针 `i32*`；`isPointer`）；
2. `generateArgument(type)` 建 `IrArgument`；
3. **`alloca` 一块同类型空间，把参数 `store` 进去**；
4. 符号的 `irValue` = 这个 `alloca` 地址。

> 即形参统一"落地为局部变量"，后续对形参的读写与普通局部变量走同一套
> load/store 逻辑，简化了 LVal 处理。

### 10.4 BlockVisitor（语句块）

遍历 `BlockItem`，分发到 `DeclVisitor`（声明）或 `StmtVisitor`（语句）。
不自行开作用域——作用域由调用方（函数/块语句）负责。

### 10.5 StmtVisitor（语句）

按 `Stmt.StmtType` 分发：

| 类型 | 处理 |
|------|------|
| `BLOCK_STMT` | 开子作用域 → 递归 visitBlock → 关作用域 |
| `LVAL_STMT` | `LVal = Exp;`：取 LVal 地址、求右值、类型转换、`store` |
| `EXP_STMT` | 仅求值（副作用，如函数调用） |
| `IF_STMT` | 见下 |
| `WHILE_STMT` | 见下 |
| `CONTINUE_STMT` | `br` 到 continue 栈顶块 |
| `BREAK_STMT` | `br` 到 break 栈顶块 |
| `RETURN_STMT` | `ret`；有值则先按函数返回类型转换 |
| `SKIP_STMT` | 空语句 `;`，`default -> {}` 忽略 |

**IF 翻译**（含/不含 else）：
```
不含 else:                          含 else:
    visitCond(cond, ifB, followB)      visitCond(cond, ifB, elseB)
    ifB:   stmt1; br followB           ifB:   stmt1; br followB
    followB: ...                       elseB: stmt2; br followB
                                       followB: ...
```

**WHILE 翻译**（条件前置 + 循环回跳）：
```
    br beginB
beginB:  visitCond(cond, bodyB, followB)   ← 每轮判条件
bodyB:   push continue=beginB, break=followB
         stmt1
         pop
         br beginB                          ← 回跳判条件
followB: ...
```

`break`/`continue` 通过 `IrBuilder` 的两个栈定位目标块，天然支持嵌套循环。

### 10.6 ExpVisitor（表达式 → 运行期求值）

自顶向下递归下降，与文法层级一一对应：

```
visitExp → visitAddExp → visitMulExp → visitUnaryExp → visitUnaryExp2
                                                          ├── visitPrimaryExp
                                                          │     ├── visitLVal
                                                          │     ├── 常量 (ExpComputer)
                                                          │     └── (Exp)
                                                          └── visitFunc (函数调用)
```

- **二元运算**（Add/Mul）：先算两侧，`computeResultType` 求提升目标，两侧
  `toTargetType` 转换后 `generateBinaryOperator`。
- **一元运算**（`visitUnaryExp`）：从内层 UnaryExp2 起，逐个外层运算符处理：
  - `NOT`：`icmp eq value, 0`（结果 i1）
  - `MINUS`：`0 - value`
  - `PLUS`：无操作
  > 前缀符在 AST 里被包为 `UnaryOp` 结点，取运算符要 `getComponent(i).getComponent(0)`
  > 再拿到内部 `TokenNode`。
- **LVal**（`visitLVal` / `getLValAddr`）：
  - 普通数组：`getelementptr`（带前导 0）逐维定位。
  - 指针形参：先 `load` 出真实指针，再 `getelementptr`（无前导 0）。
  - `isAddr=true` 返回地址（左值/传数组），否则 `load` 出值（右值）。
- **函数调用**（`visitFunc`）：
  1. `starttime`/`stoptime` → 注入源码行号作为 i32 实参（见 §11）。
  2. `putf` → `visitPutf`（字符串首参落地 + 变参）。
  3. 普通调用 → 逐实参按形参类型 `visitCallArg`（指针参走数组退化，标量走
     `toTargetType`），`generateCallInst`。

**类型转换 `toTargetType(value, targetType)`**（隐式转换总闸）：

| from \ to | float | int | bool(i1) |
|-----------|-------|-----|----------|
| **float** | 原样 | `fptosi` | `fcmp ne 0` |
| **int** | `sitofp` | 原样 | `icmp ne 0` |
| **bool** | `sitofp` | `zext` | 原样 |

**短路求值**（`visitCond`/`visitLOrExp`/`visitLAndExp`）：`||`/`&&` 用
基本块跳转实现短路——每个子条件求值后 `br` 到"下一判定块 / 目标块"，不产生
布尔中间变量，符合 C 短路语义。

### 10.7 ExpComputer（表达式 → 编译期常量折叠）

结构与 `ExpVisitor` 平行，但**不生成指令**，返回 `IrConstant`。用于：
数组维度、`const` 初值、全局变量初值、`ExpVisitor` 中遇到的常量 PrimaryExp。

- `computeLVal`：读取符号的 `value`（编译期常量）；数组则按下标递归取
  `getBasicValue`。
- `computeValueConst`：`INTCONST` → `Integer.decode`（支持 `0x`/`0` 前缀）；
  `FLOATCONST` → `Float.parseFloat`。
- 一元/二元折叠转调 `IrConstant.computeUnary/computeBinary`。

---

## 11. 运行时库 LibFunction

`src/midend/llvm/frame/LibFunction.java`。在 `Visitor.visit` 最开始调用
`registerAll()`，把 13 个 SysY 运行时函数预注册到 module 与全局符号表，使得
后续对它们的调用与普通函数走同一条 `getSymbol → generateCallInst` 路径。

**注册的函数**（保留原名，输出为 `declare`）：

| 符号表 key | IR 符号 | 声明 |
|-----------|---------|------|
| getint | `@getint` | `declare i32 @getint()` |
| getch | `@getch` | `declare i32 @getch()` |
| getfloat | `@getfloat` | `declare float @getfloat()` |
| getarray | `@getarray` | `declare i32 @getarray(i32*)` |
| getfarray | `@getfarray` | `declare i32 @getfarray(float*)` |
| putint | `@putint` | `declare void @putint(i32)` |
| putch | `@putch` | `declare void @putch(i32)` |
| putfloat | `@putfloat` | `declare void @putfloat(float)` |
| putarray | `@putarray` | `declare void @putarray(i32, i32*)` |
| putfarray | `@putfarray` | `declare void @putfarray(i32, float*)` |
| **starttime** | `@_sysy_starttime` | `declare void @_sysy_starttime(i32)` |
| **stoptime** | `@_sysy_stoptime` | `declare void @_sysy_stoptime(i32)` |
| **putf** | `@putf` | `declare void @putf(i8*, ...)` |

**三处特殊处理**：
1. **命名**：库函数**不经 NameAllocator**，直接用 `@原名`，保证链接
   `libsysy.a` 时符号可解析。
2. **计时函数**：源码写 `starttime()` / `stoptime()`（无参），但它们是宏，
   实际链接符号为 `_sysy_starttime` / `_sysy_stoptime` 且需传**源码行号**。
   `ExpVisitor.visitFunc` 检测到调用名是 `starttime`/`stoptime` 时，取被调
   `Ident` 的 `getLineId()`（源码行号，来自词法 token），注入为唯一 i32 实参：
   ```
   call void @_sysy_starttime(i32 <行号>)
   ```
   行号语义等价于 C 的 `__LINE__`，供运行时库计时报告 `Timer#..@起-止行号` 标识。
3. **putf 变参**：第一个实参为字符串字面量 → `IrGlobalString` 落地 + GEP 取
   `i8*`；其余实参运行期求值；`CallInst` 用变参语法
   `call void (i8*, ...) @putf(...)`。

---

## 12. 端到端示例

SysY 源码：
```c
int main() {
    int n = getint();
    int a[10];
    int m = getarray(a);
    starttime();
    putf("m=%d\n", m);
    stoptime();
    return 0;
}
```

生成 IR（要点）：
```llvm
@s0 = private unnamed_addr constant [6 x i8] c"m=%d\0A\00"

declare i32 @getint()
declare i32 @getarray(i32*)
declare void @_sysy_starttime(i32)
declare void @_sysy_stoptime(i32)
declare void @putf(i8*, ...)
; ... 其余库函数声明 ...

define dso_local i32 @main() {
b0:
    %l12 = alloca i32                                  ; n 的地址
    %l13 = call i32 @getint()
    store i32 %l13, i32* %l12
    %l14 = alloca [10 x i32]                           ; a
    %l15 = alloca i32                                  ; m 的地址
    %l16 = getelementptr inbounds [10 x i32], [10 x i32]* %l14, i32 0, i32 0
    %l17 = call i32 @getarray(i32* %l16)               ; 数组退化为 i32*
    store i32 %l17, i32* %l15
    call void @_sysy_starttime(i32 5)                  ; 注入源码行号 5
    %l19 = getelementptr inbounds [6 x i8], [6 x i8]* @s0, i32 0, i32 0
    %l20 = load i32, i32* %l15
    call void (i8*, ...) @putf(i8* %l19, i32 %l20)     ; 变参调用
    call void @_sysy_stoptime(i32 7)                   ; 注入源码行号 7
    ret i32 0
}
```

---

## 备注
- GlobalString 处解析**存疑**
- ExpVisitor.visitLVal 处的实现并不**优雅**
- 运行时库是否需要手动实现，此处似乎有优化空间，现在还没实现。
- **putf 的 float 参数**：当前按 `float`（32位）传入变参；C 变参默认实参提升
  会将其提升为 `double`，若与 `libsysy.a` 的 `va_arg(double)` 读取不一致可能
  出错。

## 附：关键设计取舍与已知简化

- **形参落地为 alloca**：牺牲少量冗余 load/store，换取 LVal 读写逻辑统一。
- **alloca 提到 entry 首部**：`generateAllocaInst` 把每个 `alloca` 挂到函数
  entry 块的 alloca 序列末尾（`insertAfterLastAlloca`，保持声明序），保证所有可提升
  变量都被 entry 支配——这是 `-O1` mem2reg 支配性分析的前置。语义中性、对后端零影响。
- **符号表仅生成期有效**：名字解析完即弃，不参与后端。
- **控制流清理下沉到 `-O1` pass**：IR 生成期不清空块/不可达块、终结指令后可能有冗余，
  由 `CfgNormalize`（`pass/transform/`）在 `-O1` 统一规范化；`-O0` 保留简化形态。
- **`IrBoolType.zero()` 返回 i32 0**：为一元运算对 i1 取零值服务，存在 i1/i32
  的轻微类型不一致，后续经 `toTargetType` 归一。
