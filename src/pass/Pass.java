package pass;

import CLI.CompileSession;
import midend.llvm.frame.IrModule;

public abstract class Pass {
    private static CompileSession session;

    protected final IrModule module;

    public Pass(IrModule module) {
        this.module = module;
    }

    public static void setSession(CompileSession session) {
        Pass.session = session;
    }

    protected static CompileSession getSession() {
        return session;
    }

    public String getName() {
        return getClass().getSimpleName();
    }

    public abstract Result run();
}
