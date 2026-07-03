package pass.rslt;

import pass.Result;

public class TransformResult extends Result {
    private boolean transformed = false;

    public TransformResult(boolean transformed) {
        this.transformed = transformed;
    }

    public boolean isTransformed() {
        return transformed;
    }
}
