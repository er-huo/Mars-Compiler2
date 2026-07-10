package midend.llvm.global;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;

public class IrGlobalValue extends IrValue {
    private IrConstant value;

    public IrGlobalValue(IrType type, String name, IrConstant value) {
        super(type, name);
        this.value = value;
    }

    @Override
    public String toString() {
        return name + " = dso_local global " + value;
    }
}
