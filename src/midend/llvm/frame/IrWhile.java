package midend.llvm.frame;

import midend.IrUser;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

public class IrWhile extends IrUser {
    public IrWhile() {
        super(IrTypeFactory.getVoidType());
    }
}
