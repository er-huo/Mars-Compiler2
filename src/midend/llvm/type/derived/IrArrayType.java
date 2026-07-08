package midend.llvm.type.derived;

import midend.llvm.IrValue;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.type.IrType;

public class IrArrayType extends IrType {
    private IrType elementType;
    private int len;

    private static IrArrayValue ZERO = null;
    private static IrArrayValue ONE = null;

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

    public IrArrayValue ZERO() {
        if (ZERO != null) {
            return ZERO;
        }
        IrArrayValue arrayValue = new IrArrayValue(this);
        for (int i = 1; i <= len; i++) {
            arrayValue.addIrConstant(elementType.ZERO());
        }
        ZERO = arrayValue;
        return ZERO;
    }

    @Override
    public IrArrayValue ONE() {
        if (ONE != null) {
            return ONE;
        }
        IrArrayValue arrayValue = new IrArrayValue(this);
        for (int i = 1; i <= len; i++) {
            arrayValue.addIrConstant(elementType.ONE());
        }
        ONE = arrayValue;
        return ONE;
    }


}
