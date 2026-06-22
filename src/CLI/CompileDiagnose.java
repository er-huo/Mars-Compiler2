package CLI;

import util.Error;
import util.IO;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

public class CompileDiagnose {
    private final boolean dumpError;
    private final ArrayList<Error> errors = new ArrayList<>();
    private final StringBuilder content;
    private final CompileLog log;

    public CompileDiagnose(boolean dumpError, CompileLog log) {
        this.dumpError = dumpError;
        this.content = new StringBuilder();
        this.log = log;
    }

    public void error(Error.Type type, String info, int line) {
        Error e = new Error(type, info, line);
        errors.add(e);
        content.append(e).append(System.lineSeparator());
        log.log(e.toString());
    }

    public void dump() throws IOException {
        if (dumpError && fail()) {
            IO.write(IO.Type.ERROR, content.toString());
        }
    }

    public boolean success() {
        return errors.isEmpty();
    }

    public boolean fail() {
        return !errors.isEmpty();
    }

}
