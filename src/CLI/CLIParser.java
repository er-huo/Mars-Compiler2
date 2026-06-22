package CLI;

import util.Global;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class CLIParser {

    public CompileOptions parse(String[] args) {
        Path srcPath = null;
        Path dstPath = null;
        String targetLanguage = Global.DEFAULT_TARGET_LANGUAGE;
        OptLevel level = Global.DEFAULT_OPT_LEVEL;
        boolean dumpTokens = Global.DEFAULT_DUMP_TOKENS;
        boolean dumpAST = Global.DEFAULT_DUMP_AST;
        boolean dumpIR = Global.DEFAULT_DUMP_IR;
        boolean dumpTarget = Global.DEFAULT_DUMP_TARGET;
        boolean dumpLog = Global.DEFAULT_DUMP_LOG;
        boolean dumpReport = Global.DEFAULT_DUMP_REPORT;
        boolean dumpError = Global.DEFAULT_DUMP_ERROR;
        boolean testMode = Global.DEFAULT_TEST_MODE;

        List<String> freeArgs = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "-O0" -> level = OptLevel.O0;
                case "-O1" -> level = OptLevel.O1;
                case "-O2" -> level = OptLevel.O2;

                case "-S" -> dumpTarget = true;
                case "-tk", "--dump-tokens" -> dumpTokens = true;
                case "-ast", "--dump-ast" -> dumpAST = true;
                case "-ir", "--dump-ir" -> dumpIR = true;
                case "-lg", "--dump-log" -> dumpLog = true;
                case "-rp", "--dump-report" -> dumpReport = true;
                case "-e", "--dump-error" -> dumpError = true;
                case "-test" -> testMode = true;
                case "-o" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("missing output path after -o");
                    }
                    dstPath = Path.of(args[++i]);
                }
                default -> {
                    if (arg.startsWith("-")) {
                        throw new IllegalArgumentException("unknown option: " + arg);
                    }
                    freeArgs.add(arg);
                }
            }
        }

        if (freeArgs.size() != 1) {
            throw new IllegalArgumentException("exactly one input file is required");
        }
        srcPath = Path.of(freeArgs.get(0));

        if (dstPath == null) {
            String fileName = srcPath.getFileName().toString();
            int dot = fileName.lastIndexOf('.');
            String baseName = dot >= 0 ? fileName.substring(0, dot) : fileName;
            dstPath = Path.of(baseName + Global.DEFAULT_FILE_EXTENSION);
        }

        return new CompileOptions(
                srcPath,
                dstPath,
                targetLanguage,
                level,
                dumpTokens,
                dumpAST,
                dumpIR,
                dumpTarget,
                dumpLog,
                dumpReport,
                dumpError,
                testMode
        );
    }

    public static CLIParser getInstance() {
        return new CLIParser();
    }
}
