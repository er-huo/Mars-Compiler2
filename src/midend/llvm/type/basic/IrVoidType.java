package midend.llvm.type.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;

public class IrVoidType extends IrType {
    @Override
    public boolean isVoid() {
        return true;
    }

    @Override
    public IrConstant ZERO() {
        return null;
    }

    @Override
    public IrConstant ONE() {
        return null;
    }

    @Override
    public String toString() {
        return "void";
    }
}
