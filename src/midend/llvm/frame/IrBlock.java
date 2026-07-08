package midend.llvm.frame;

import midend.IrUser;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

public class IrBlock extends IrUser {
    public IrBlock() {
        super(IrTypeFactory.getBoolType());
    }

    public void addInstr(IrInstruction irInstruction) {
        addUsee(irInstruction);
    }
}
