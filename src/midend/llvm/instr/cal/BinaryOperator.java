package midend.llvm.instr.cal;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class BinaryOperator extends IrInstruction {
    public BinaryOperator(IrType irType) {
        super(irType);
    }
}
