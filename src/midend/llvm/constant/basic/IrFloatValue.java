package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

public class IrFloatValue extends IrConstant {
    private float value;

    public IrFloatValue(float value) {
        super(IrTypeFactory.getFloatType(), String.valueOf(value));
        this.value = value;
    }

    public float getValue() {
        return value;
    }

    @Override
    public String toString() {
        return type + " " + value;
    }
}
