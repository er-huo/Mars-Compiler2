package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;

public class IrIntValue extends IrConstant {
    private int value;

    public IrIntValue(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}
