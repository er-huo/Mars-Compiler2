package midend.llvm.frame;

import midend.IrUser;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

public class IrBlock extends IrUser {
    public IrBlock() {
        super(IrTypeFactory.getBoolType());
    }
}
