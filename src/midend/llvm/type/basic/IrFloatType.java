package midend.llvm.type.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.type.IrType;

public class IrFloatType extends IrType {

    IrFloatType() {}

    @Override
    public IrConstant zero() {
        return new IrFloatValue(0);
    }

    @Override
    public boolean isFloat() {
        return true;
    }

    @Override
    public String toString() {
        return "float";
    }
}
