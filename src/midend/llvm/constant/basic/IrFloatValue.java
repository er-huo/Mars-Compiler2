package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

public class IrFloatValue extends IrConstant {
    private float value;

    public IrFloatValue(float value) {
        super(IrTypeFactory.getFloatType());
        this.value = value;
    }

    public float getValue() {
        return value;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(getIrType().toString()).append(" ").append(value);
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        return toString().equals(o.toString());
    }

    @Override
    public int hashCode() {
        return Float.hashCode(value);
    }
}
