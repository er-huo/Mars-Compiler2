package midend.llvm.instr;

import midend.IrUser;
import midend.llvm.type.IrType;

public class IrInstruction extends IrUser {
    public IrInstruction(IrType irType) {
        super(irType);
    }
}
