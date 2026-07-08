package midend.llvm.instr.other;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class MoveInst extends IrInstruction {
    public MoveInst(IrType irType) {
        super(irType);
    }
}
