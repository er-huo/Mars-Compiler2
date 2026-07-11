package midend.llvm.type.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;

public class IrByteType extends IrType {

    IrByteType() {}

    @Override
    public IrConstant zero() {
        return null;
    }

    @Override
    public String toString() {
        return "i8";
    }
}