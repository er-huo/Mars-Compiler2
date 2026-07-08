package midend.llvm.instr.cal;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class FptosiInst extends IrInstruction {
    public FptosiInst(IrType irType) {
        super(irType);
    }
}
