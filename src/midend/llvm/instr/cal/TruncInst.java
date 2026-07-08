package midend.llvm.instr.cal;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class TruncInst extends IrInstruction {
    public TruncInst(IrType irType) {
        super(irType);
    }
}
