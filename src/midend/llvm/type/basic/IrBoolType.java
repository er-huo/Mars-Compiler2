package midend.llvm.type.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;

public class IrBoolType extends IrType {

    IrBoolType() {}

    @Override
    public String toString() {
        return "i1";
    }

    @Override
    public IrConstant ZERO() { //todo
        return null;
    }

    @Override
    public IrConstant ONE() {
        return null;
    }
}
