package pass.tpass;

import pass.Pass;
import pass.Result;
import pass.rslt.TransformResult;

public abstract class TransformPass extends Pass {
    @Override
    public Result run() {
        return new TransformResult(transform());
    }

    public abstract boolean transform();
}
