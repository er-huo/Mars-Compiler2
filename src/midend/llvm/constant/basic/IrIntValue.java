package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

public class IrIntValue extends IrConstant {
    private int value;

    public IrIntValue(int value) {
        super(IrTypeFactory.getIntType(), String.valueOf(value));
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
