package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.type.IrType;

public class IrArgument extends IrValue {

    public IrArgument(IrType type, String name) {
        super(type, name);
    }

    @Override
    public String toString() {
        return type + " " + name;
    }
}
