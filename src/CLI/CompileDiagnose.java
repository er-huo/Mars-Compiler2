package CLI;

import util.Error;
import util.IO;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class CompileDiagnose {
    private final boolean dumpDiagnose;
    private final StringBuilder content;
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final CompileLog log;

    public CompileDiagnose(boolean dumpDiagnose, CompileLog log) {
        this.dumpDiagnose = dumpDiagnose;
        this.content = new StringBuilder();
        this.log = log;
    }

    public void error(Error.Type type, String info, int line) {
        Error e = new Error(type, info, line);
        content.append(e).append(System.lineSeparator());
        log.log(e.toString());
    }

    public void dump() throws IOException {
        if (dumpDiagnose) {
            IO.write(IO.Type.ERROR, content.toString());
        }
    }

}
