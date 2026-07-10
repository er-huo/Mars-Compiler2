package midend.llvm.type.derived;

import midend.llvm.constant.IrConstant;
import midend.llvm.constant.derived.IrArrayValue;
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
    public IrConstant zero() {
        IrArrayValue value = new IrArrayValue(this);
        for (int i = 0; i < len; i++) {
            value.addElementValue(elementType.zero());
        }
        return value;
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
