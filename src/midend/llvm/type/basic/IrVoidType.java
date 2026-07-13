package midend.llvm.type.basic;


import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;

public class IrVoidType extends IrType {
    IrVoidType() {};

    @Override
    public boolean isVoid() {
        return true;
    }

    @Override
    public IrConstant zero() {
        return null;
    }

    @Override
    public String toString() {
        return "void";
    }
}
