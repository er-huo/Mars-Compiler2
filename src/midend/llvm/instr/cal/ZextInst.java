package midend.llvm.instr.cal;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class ZextInst extends IrInstruction {
    public ZextInst(IrType irType) {
        super(irType);
    }
}
