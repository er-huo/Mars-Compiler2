package midend.llvm.type.derived;

import midend.llvm.type.IrType;

public class IrPointerType extends IrType {
    private IrType referenceType;

    IrPointerType(IrType referenceType) {
        super(64, 64);
        this.referenceType = referenceType;
    }

    @Override
    public String toString() {
        return referenceType + "*";
    }
}
