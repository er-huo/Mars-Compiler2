package midend.llvm.type.derived;

import midend.llvm.type.IrType;

public class IrArrayType extends IrType {
    private IrType elementType;
    private int len;

    IrArrayType(IrType elementType, int len) {
        super(elementType.getSizeOf() * len, elementType.getAlignOf());
        this.elementType = elementType;
        this.len = len;
    }

    public IrType getElementType() {
        return elementType;
    }

    public int getLen() {
        return len;
    }

    @Override
    public String toString() {
        return "[" + len + " x " + elementType + "]";
    }
}
