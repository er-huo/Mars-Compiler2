package midend.llvm.instr.cal;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;


public class BinaryOperator extends IrInstruction {

    public enum OpType {
        ADD, SUB, MUL, DIV, REM
    }

    private final OpType opType;
    private final IrValue lhs;
    private final IrValue rhs;
    private final IrType resultType;

    public BinaryOperator(OpType opType, IrValue lhs, IrValue rhs) {
        if (!lhs.getType().equals(rhs.getType())) {
            throw new IllegalArgumentException(
                    "BinaryOperator requires both operands have the same type, but got "
                            + lhs.getType() + " and " + rhs.getType()
            );
        }
        super(lhs.getType());
        this.opType = opType;
        this.lhs = lhs;
        this.rhs = rhs;
        this.resultType = lhs.getType();
    }

    private String getLlvmOpcode() {
        boolean isFloat = resultType.isFloat();
        switch (opType) {
            case ADD: return isFloat ? "fadd" : "add";
            case SUB: return isFloat ? "fsub" : "sub";
            case MUL: return isFloat ? "fmul" : "mul";
            case DIV: return isFloat ? "fdiv" : "sdiv";
            case REM: return isFloat ? "frem" : "srem";
            default: throw new UnsupportedOperationException("Unsupported opType: " + opType);
        }
    }

    @Override
    public String toString() {
        String opcode = getLlvmOpcode();
        return String.format("%s = %s %s %s, %s",
                getName(), opcode, resultType, lhs.getName(), rhs.getName());
    }

    public OpType getOpType() { return opType; }

    public IrValue getLhs() { return lhs; }

    public IrValue getRhs() { return rhs; }

    public IrType getResultType() { return resultType; }
}