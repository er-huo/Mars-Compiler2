package pass.tpass;

import midend.llvm.frame.IrModule;
import pass.Pass;
import pass.Result;
import pass.rslt.TransformResult;

public abstract class TransformPass extends Pass {
    public TransformPass(IrModule module) {
        super(module);
    }

    @Override
    public Result run() {
        return new TransformResult(transform());
    }

    public abstract boolean transform();
}
