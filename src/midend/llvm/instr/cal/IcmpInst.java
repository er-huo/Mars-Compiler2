package midend.llvm.instr.cal;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class IcmpInst extends IrInstruction {
    public IcmpInst(IrType irType) {
        super(irType);
    }
}
