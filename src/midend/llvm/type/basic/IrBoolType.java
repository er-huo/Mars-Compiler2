package midend.llvm.type.basic;

import midend.llvm.type.IrType;

public class IrBoolType extends IrType {

    IrBoolType() {}

    @Override
    public String toString() {
        return "i1";
    }
}
