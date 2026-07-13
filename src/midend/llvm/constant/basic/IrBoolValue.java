package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

public class IrBoolValue extends IrConstant {
    private int value;

    public IrBoolValue(int value) {
        super(IrTypeFactory.getBoolType(), String.valueOf(value));
        this.value = value;
    }

    public int getValue() {
        return value;
    }

    @Override
    public String toString() {
        return type + " " + value;
    }
}
