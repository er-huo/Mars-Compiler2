package midend.llvm.type.basic;

import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.type.IrType;

public class IrFloatType extends IrType {
    private IrFloatValue ZERO = null;
    private IrFloatValue ONE = null;

    IrFloatType() {}


    @Override
    public boolean isFloat() {
        return true;
    }

    @Override
    public String toString() {
        return "float";
    }

    @Override
    public IrFloatValue ZERO() {
        if (ZERO != null)
            return ZERO;
        ZERO = new IrFloatValue(0);
        return ZERO;
    }

    @Override
    public IrFloatValue ONE() {
        if (ONE != null)
            return ONE;
        ONE = new IrFloatValue(0);
        return ONE;
    }
}
