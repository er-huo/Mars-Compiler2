package midend.llvm.type.basic;

import midend.llvm.type.IrType;

public class IrFloatType extends IrType {

    IrFloatType() {}

    @Override
    public boolean isFloat() {
        return true;
    }

    @Override
    public String toString() {
        return "float";
    }
}
