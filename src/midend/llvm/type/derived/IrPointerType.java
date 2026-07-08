package midend.llvm.type.derived;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;

public class IrPointerType extends IrType {
    private IrType referenceType;

    public IrPointerType(IrType referenceType) {
        this.referenceType = referenceType;
    }

    @Override
    public String toString() {
        return referenceType + "*";
    }

    @Override
    public IrConstant ZERO() {
        return null;
    }

    @Override
    public IrConstant ONE() {
        return null;
    }
}
