package CLI;

import java.nio.file.Path;

public record CompileOptions(
        Path srcPath,
        Path dstPath,
        String targetLanguage,
        OptLevel level,
        Boolean dumpTokens,
        Boolean dumpAST,
        Boolean dumpIR,
        Boolean dumpTarget,
        Boolean dumpLog,
        Boolean dumpReport,
        Boolean dumpError,
        Boolean testMode

) {


}
