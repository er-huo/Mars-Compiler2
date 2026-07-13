package midend.llvm.type.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrBoolValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.type.IrType;

public class IrBoolType extends IrType {

    IrBoolType() {}

    @Override
    public boolean isBool() {
        return true;
    }

    @Override
    public IrConstant zero() {
        return new IrBoolValue(0);
    }

    @Override
    public String toString() {
        return "i1";
    }
}
