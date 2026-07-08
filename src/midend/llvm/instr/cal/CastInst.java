package midend.llvm.instr.cal;

import midend.IrUser;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class CastInst extends IrInstruction {
    public CastInst(IrType irType) {
        super(irType);
    }
}
