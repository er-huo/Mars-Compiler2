package pass.apass;

import pass.Pass;
import pass.Result;

public abstract class AnalysePass extends Pass {

    @Override
    public Result run() {
        return analyse();
    }

    public abstract Result analyse();
}
