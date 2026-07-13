package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

public class IrFloatValue extends IrConstant {
    private float value;

    public IrFloatValue(float value) {
        super(IrTypeFactory.getFloatType(), toHexString(value));
        this.value = value;
    }

    public float getValue() {
        return value;
    }

    public static String toHexString(float value) {
        long bits = Double.doubleToLongBits(value);
        return String.format("0x%016X", bits);
    }

    @Override
    public String toString() {
        return type + " " + name;
    }
}
