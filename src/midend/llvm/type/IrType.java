package midend.llvm.type;

import midend.llvm.constant.IrConstant;

public abstract class IrType {

    public boolean isArray() {
        return false;
    }

    public boolean isInt() {
        return false;
    }

    public boolean isBool() {
        return false;
    }

    public boolean isFloat() {
        return false;
    }

    public boolean isPointer() {
        return false;
    }

    public boolean isVoid() {
        return false;
    }

    public static IrType computeResultType(IrType lhs, IrType rhs) {
        if (lhs.isFloat()) {
            return lhs;
        }
        else if (lhs.isInt()) {
            return rhs.isFloat() ? rhs : lhs;
        }
        else {
            return rhs;
        }
    }

    public abstract IrConstant zero();
}
