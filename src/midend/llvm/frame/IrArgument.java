package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.type.IrType;

public class IrArgument {
    private IrType type;
    private IrValue value;

    public IrArgument() {

    }

    public void addPara(IrType type, IrValue value) {
        this.type = type;
        this.value = value;
    }

    public IrType getType() {
        return type;
    }

    public IrValue getValue() {
        return value;
    }
}
