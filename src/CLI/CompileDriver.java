package CLI;

import util.IO;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class CompileDriver {
    private final CLIParser parser = CLIParser.getInstance();
    private CompileSession session;

    public void run(String[] args) throws IOException {
        CompileOptions options = parser.parse(args);
        this.session = new CompileSession(options);
        IO.configure(options.testMode(), options.srcPath());

    }

    public CompileSession getSession() {
        return session;
    }

    public static CompileDriver getInstance() {
        return new CompileDriver();
    }
}
