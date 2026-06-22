package CLI;

import util.IO;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class CompileLog {
    private final boolean dumpLog;
    private final StringBuilder content;
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public CompileLog(Boolean dumpLog) {
        this.dumpLog = dumpLog;
        this.content = new StringBuilder();
    }

    public void log(String text) {
        String line = "[" + LocalDateTime.now().format(FORMATTER) + "] " + text;
        content.append(line).append(System.lineSeparator());
        System.out.println(line);
    }

    public void dump() throws IOException {
        if (dumpLog) {
            IO.write(IO.Type.LOG, content.toString());
        }
    }
}
