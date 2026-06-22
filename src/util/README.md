# util工具包

## Global
记录全局常量，包含如下：

### CLI Default Values
| 属性名                       | 描述                      |
|---------------------------|-------------------------|
| `DEFAULT_TARGET_LANGUAGE` | 默认目标语言，值为 `"riscv"`     |
| `DEFAULT_OPT_LEVEL`       | 默认优化等级，值为 `OptLevel.O0` |
| `DEFAULT_DUMP_TOKENS`     | 默认是否打印词法单元，值为 `false`   |
| `DEFAULT_DUMP_AST`        | 默认是否打印抽象语法树，值为 `false`  |
| `DEFAULT_DUMP_IR`         | 默认是否打印中间表示，值为 `false`   |
| `DEFAULT_DUMP_TARGET`     | 默认是否打印目标代码，值为 `false`   |
| `DEFAULT_DUMP_LOG`        | 默认是否打印日志，值为 `false`     |
| `DEFAULT_DUMP_REPORT`     | 默认是否打印报告，值为 `false`     |
| `DEFAULT_DUMP_ERROR`      | 默认是否打印错误信息，值为 `false`   |
| `DEFAULT_TEST_MODE`       | 默认是否开启测试模式，值为 `false`   |
| `DEFAULT_FILE_EXTENSION`  | 默认文件扩展名，值为 `".s"`       |


---

## IO
提供输入输出方法，现在提供方法如下：
- write(Path path, String content)：指定路径输出（目标代码文件）
- write(IO.Type type, String content)：对中间输出文件默认输出到output/下相应文件夹内；若开启测试模式，则输出到test/下对应文件夹，文件名优先使用输入文件所在case目录名，加`.txt`

> IO.Type包括 Token、Ast、Ir、Log、Report、Error

## Error
记录错误信息，包括属性如下
- info(String)：错误描述信息
- type(Error.Type)：错误类型
- line(int)： 错误行数

### Error.Type
待定 Todo