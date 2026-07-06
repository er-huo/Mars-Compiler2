package midend.llvm.type.basic;

import midend.llvm.type.IrType;

public class IrIntType extends IrType {

    IrIntType() {
        super(32, 32);
    }

    @Override
    public String toString() {
        return "i32";
    }
}
