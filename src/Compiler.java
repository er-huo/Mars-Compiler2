import CLI.CompileDriver;

import java.io.IOException;

public class Compiler {
    public static void main(String[] args) throws IOException {
        CompileDriver compileDriver = CompileDriver.getInstance();
        compileDriver.run(args);

    }
}
