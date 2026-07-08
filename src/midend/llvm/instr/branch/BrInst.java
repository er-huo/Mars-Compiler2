package midend.llvm.instr.branch;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class BrInst extends IrInstruction {
    public BrInst(IrType irType) {
        super(irType);
    }
}
