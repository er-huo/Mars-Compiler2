package midend.llvm.type.derived;

import midend.llvm.type.IrType;

public class IrArrayType extends IrType {
    private IrType elementType;
    private int len;

    IrArrayType(IrType elementType, int len) {
        this.elementType = elementType;
        this.len = len;
    }

    @Override
    public String toString() {
        return "[" + len + " x " + elementType + "]";
    }
}
