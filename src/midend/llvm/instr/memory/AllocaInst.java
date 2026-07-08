package midend.llvm.instr.memory;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class AllocaInst extends IrInstruction {

    public AllocaInst(IrType irType) {
        super(irType);
    }
}
