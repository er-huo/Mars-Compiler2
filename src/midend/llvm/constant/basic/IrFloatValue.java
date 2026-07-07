package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;

public class IrFloatValue extends IrConstant {
    private float value;

    public IrFloatValue(float value) {
        this.value = value;
    }

    public float getValue() {
        return value;
    }
}
