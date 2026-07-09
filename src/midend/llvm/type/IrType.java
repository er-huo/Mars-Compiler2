package midend.llvm.type;

import midend.llvm.constant.IrConstant;

public abstract class IrType {

    public boolean isArray() {
        return false;
    }

    public boolean isInt() {
        return false;
    }

    public boolean isFloat() {
        return false;
    }

    public abstract IrConstant zero();
}
