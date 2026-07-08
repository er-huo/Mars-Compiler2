package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

public class IrIntValue extends IrConstant {
    private int value;

    public IrIntValue(int value) {
        super(IrTypeFactory.getIntType());
        this.value = value;
    }

    public int getValue() {
        return value;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(getIrType().toString()).append(" ").append(value);
        return sb.toString();
    }

    public boolean equals(Object o) {
        return toString().equals(o.toString());
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(value);
    }
}
