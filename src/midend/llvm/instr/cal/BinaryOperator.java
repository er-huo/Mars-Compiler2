package midend.llvm.instr.cal;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

public class BinaryOperator extends IrInstruction {
    public BinaryOperator(IrValue lhs, IrValue rhs, OP op) {
        super(IrTypeFactory.getVoidType()); // to set
    }

    public enum OP {
        ADD,
        SUB,
        MUL,
        DIV,
        REM,
    }
}
