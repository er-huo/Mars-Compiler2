package midend.llvm.type;

import midend.llvm.IrValue;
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

    public boolean isVoid() {return false;}

    public abstract IrConstant ZERO();

    public abstract IrConstant ONE();

    @Override
    public boolean equals(Object o) {
        return toString().equals(o.toString());
    }
}
