package midend.llvm.instr.cal;

import frontend.lexer.TokenType;
import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;

public class BinaryOperator extends IrInstruction {
    public enum OpType {
        ADD, SUB, MUL, SDIV, SREM,
        FADD, FSUB, FMUL, FDIV, FREM
    }

    private IrValue lhs;
    private IrValue rhs;
    private OpType opType;

    public BinaryOperator(String name, TokenType type, IrValue lhs, IrValue rhs) {
        super(lhs.getType(), name);
        this.lhs = lhs;
        this.rhs = rhs;
        opType = getOpType(type);
    }

    public OpType getOpType(TokenType type) {
        boolean isFloat = this.type.isFloat();
        return switch (type) {
            case PLUS -> isFloat ? OpType.FADD : OpType.ADD;
            case MINUS -> isFloat ? OpType.FSUB : OpType.SUB;
            case MUL -> isFloat ? OpType.FMUL : OpType.MUL;
            case DIV -> isFloat ? OpType.FDIV : OpType.SDIV;
            case MOD -> isFloat ? OpType.FREM : OpType.SREM;
            default -> null;
        };
    }

    public OpType getOpType() {
        return opType;
    }

    public IrValue getLhs() {
        return lhs;
    }

    public IrValue getRhs() {
        return rhs;
    }

    @Override
    public String toString() {
        return name + " = " + opType.toString().toLowerCase() + " " + type
                + " " + lhs.getName() + ", " + rhs.getName();
    }
}
