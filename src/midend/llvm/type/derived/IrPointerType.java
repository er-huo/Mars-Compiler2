package midend.llvm.type.derived;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;

public class IrPointerType extends IrType {
    private IrType referenceType;

    IrPointerType(IrType referenceType) {
        this.referenceType = referenceType;
    }

    @Override
    public boolean isPointer() {
        return true;
    }

    public IrType getReferenceType() {
        return referenceType;
    }

    @Override
    public IrConstant zero() {
        return null;
    }

    @Override
    public String toString() {
        return referenceType + "*";
    }
}
