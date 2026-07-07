package midend.llvm.type.derived;

import midend.llvm.type.IrType;

public class IrArrayType extends IrType {
    private IrType elementType;
    private int len;

    IrArrayType(IrType elementType, int len) {
        this.elementType = elementType;
        this.len = len;
    }

    public int getLen() {
        return len;
    }

    public IrType getElementType() {
        return elementType;
    }

    @Override
    public boolean isArray() {
        return true;
    }

    @Override
    public String toString() {
        return "[" + len + " x " + elementType + "]";
    }
}
