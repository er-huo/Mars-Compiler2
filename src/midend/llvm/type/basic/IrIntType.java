package midend.llvm.type.basic;

import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.type.IrType;

public class IrIntType extends IrType {
    private IrIntValue ZERO = null;
    private IrIntValue ONE = null;

    IrIntType() {}

    @Override
    public IrIntValue ZERO() {
        if (ZERO != null)
            return ZERO;
        ZERO = new IrIntValue(0);
        return ZERO;
    }

    @Override
    public IrIntValue ONE() {
        if (ONE != null)
            return ONE;
        ONE = new IrIntValue(0);
        return ONE;
    }

    @Override
    public boolean isInt() {
        return true;
    }

    @Override
    public String toString() {
        return "i32";
    }
}
