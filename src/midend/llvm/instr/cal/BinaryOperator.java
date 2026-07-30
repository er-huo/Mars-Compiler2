package midend.llvm.instr.cal;

import frontend.lexer.TokenType;
import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class BinaryOperator extends IrInstruction {
    public enum OpType {
        ADD, SUB, MUL, SDIV, SREM,
        AND, OR,
        FADD, FSUB, FMUL, FDIV, FREM
    }

    private OpType opType;

    public BinaryOperator(String name, TokenType type, IrValue lhs, IrValue rhs) {
        super(lhs.getType(), name);
        addOperand(lhs);
        addOperand(rhs);
        opType = getOpType(type);
    }

    public BinaryOperator(String name, IrType type, OpType opType, IrValue lhs, IrValue rhs) {
        super(type, name);
        addOperand(lhs);
        addOperand(rhs);
        this.opType = opType;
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
        return getOperand(0);
    }

    public IrValue getRhs() {
        return getOperand(1);
    }

    @Override
    public String toString() {
        return name + " = " + opType.toString().toLowerCase() + " " + type
                + " " + getLhs().getName() + ", " + getRhs().getName();
    }
}
