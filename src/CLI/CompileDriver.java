package CLI;

import frontend.FrontEnd;
import midend.MidEnd;
import util.IO;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class CompileDriver {
    private final CLIParser parser = CLIParser.getInstance();
    private CompileSession session;
    private FrontEnd frontEnd;
    private MidEnd midEnd;

    public void run(String[] args) throws IOException {
        CompileOptions options = parser.parse(args);
        session = new CompileSession(options);
        IO.configure(options.testMode(), options.srcPath());
        frontEnd = new FrontEnd(session);
        frontEnd.run();
        midEnd = new MidEnd(session);
        midEnd.setCompUnit(frontEnd.getCompUnit());
        midEnd.run();
    }

    public CompileSession getSession() {
        return session;
    }

    public static CompileDriver getInstance() {
        return new CompileDriver();
    }
}
