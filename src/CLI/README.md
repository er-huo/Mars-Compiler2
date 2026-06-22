# CLI层
## CompileDriver
- 向Compiler提供CLI层接口，
- 具体流程：Compiler传递args给CompileDriver，CompileDriver运行run()函数开始编译

## CLIParser
负责解析args的参数，具体参数如下：
- “-S”： 生成目标代码
- “-o + dst-url” ： 指定目标文件路径（支持绝对路径与相对路径，相对路径默认在output/文件夹下
- “-O0， -O1， -O2”： 指定优化等级
- “-tk”： 词法打印开关，输出token流，输出文件在output/token/下
- “-ast”：语法打印开关，输出ast树，输出文件在output/ast/下
- “-ir”：中间代码打印开关，输出ir，输出文件在output/ir/下
- “-lg”： 运行日志，输出在output/log/下
- “-rp”： 编译报告，输出在output/report/下
- “-e”：错误报告，输出在output/error/下
- “-test”：测试模式开关，打开后中间输出写到test/对应子目录，文件名优先使用输入文件所在case目录名，加`.txt`

## CompileOptions
保存CLI配置，具体
- **srcPath**: `Path` 【源文件路径】
- **dstPath**: `Path` 【目标文件路径】
- **targetLanguage**: `String` 【目标语言】
- **level**: `OptLevel` 【优化等级】
- **dumpTokens**: `Boolean` 【打印词法单元】
- **dumpAST**: `Boolean` 【打印抽象语法树】
- **dumpIR**: `Boolean` 【打印中间表示】
- **dumpTarget**: `Boolean` 【打印目标代码】
- **dumpLog**: `Boolean` 【打印日志】
- **dumpReport**: `Boolean` 【打印报告】
- **dumpError**: `Boolean` 【打印错误信息】
- **testMode**: `Boolean` 【测试模式开关】

## CompileSession
编译环境的单词对话，保存上下文，统一传递，包含如下：
- CompileOptions
- CompileLog
- CompileReport
- CompileDiagnose

## CompileLog
编译运行日志
- 提供log(String)方法，记录运行日志，同时打印到控制台
- 提供dump()方法，调用IO直接输出日志文件到output/log/下

## CompileReport
编译报告（暂未实现 TODO）

## CompileDiagnose
编译错误记录
- 提供error(Error.Type type, String info, int line)方法，记录错误，同时调用log打印到控制台
- 提供dump()方法，调用IOIO直接输出日志文件到output/error/下

## OptLevel
记录优化等级，当前包含
- O0
- O1
- O2
具体优化等级包含内容 TODO

## End
- 所有端的父类，提供run()方法开始，但是只在permit情况下允许运行
- **所有子类需要重写work()方法运行**
- 调用setPermit()设置permit参数
- start/finish 会统一打印阶段名；finish 还会附带本次 `End` 的运行耗时
