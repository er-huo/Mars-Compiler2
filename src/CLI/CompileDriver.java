package CLI;

import backend.BackEnd;
import backend.RiscvModule;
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
    private BackEnd backEnd;

    public void run(String[] args) throws IOException {
        CompileOptions options = parser.parse(args);
//        if (options.level() == OptLevel.O1) {
//            // 尚未实现优化，遇到 -O1 直接放弃编译，避免误当作已优化产出。
//            return;
//        }
        session = new CompileSession(options);
        IO.configure(options.testMode(), options.srcPath());
        frontEnd = new FrontEnd(session);
        frontEnd.run();
        midEnd = new MidEnd(session);
        midEnd.setCompUnit(frontEnd.getCompUnit());
        midEnd.run();
        backEnd = new BackEnd(session);
        backEnd.setIrModule(midEnd.getIrModule());
        backEnd.run();

        RiscvModule riscvModule = backEnd.getRiscvModule();
        IO.directWrite(session.getDstPath(), riscvModule.toString());

    }

    public CompileSession getSession() {
        return session;
    }

    public static CompileDriver getInstance() {
        return new CompileDriver();
    }
}
