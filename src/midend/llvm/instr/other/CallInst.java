package midend.llvm.instr.other;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class CallInst extends IrInstruction {
    public CallInst(IrType irType) {
        super(irType);
    }
}
