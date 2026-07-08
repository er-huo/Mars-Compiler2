package midend.llvm.frame;

import midend.IrUser;
import midend.llvm.IrValue;
import midend.llvm.type.IrType;

import java.util.ArrayList;

public class IrArgument extends IrUser {
    private IrType type;
    private IrValue value;

    public IrArgument(IrType irType) {
        super(irType);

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
