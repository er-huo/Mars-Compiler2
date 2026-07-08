package midend.llvm.instr.branch;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class RetInst extends IrInstruction {
    public RetInst(IrType irType) {
        super(irType);
    }
}
