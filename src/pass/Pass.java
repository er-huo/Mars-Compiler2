package pass;

import CLI.CompileSession;

public abstract class Pass {
    private static CompileSession session;

    public static void setSession(CompileSession session) {
        Pass.session = session;
    }

    public abstract Result run();
}
