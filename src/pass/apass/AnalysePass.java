package pass.apass;

import midend.llvm.frame.IrModule;
import pass.Pass;
import pass.Result;

public abstract class AnalysePass extends Pass {
    public AnalysePass(IrModule module) {
        super(module);
    }

    @Override
    public Result run() {
        return analyse();
    }

    public abstract Result analyse();
}
