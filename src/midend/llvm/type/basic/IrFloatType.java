package midend.llvm.type.basic;

import midend.llvm.type.IrType;

public class IrFloatType extends IrType {

    IrFloatType() {
        super(32, 32);
    }

    @Override
    public String toString() {
        return "float";
    }
}
