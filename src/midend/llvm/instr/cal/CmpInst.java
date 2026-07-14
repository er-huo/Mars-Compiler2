package midend.llvm.instr.cal;

import frontend.ast.exp.LAndExp;
import frontend.lexer.TokenType;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrFunction;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class CmpInst extends IrInstruction {

    public enum CmpType {
        ICMP, FCMP
    }

    public enum OpType {
        NE, EQ, SGT, SGE, SLT, SLE,
        ONE, OEQ, OGT, OGE, OLT, OLE
    }

    private CmpType cmpType;
    private OpType opType;
    private IrValue lhs;
    private IrValue rhs;

    public CmpInst(String name, TokenType type, IrValue lhs, IrValue rhs) {
        super(IrTypeFactory.getBoolType(), name);
        this.lhs = lhs;
        this.rhs = rhs;
        cmpType = lhs.getType().isFloat() ? CmpType.FCMP : CmpType.ICMP;
        opType = getOpType(type);
    }

    private OpType getOpType(TokenType type) {
        if (cmpType == CmpType.ICMP) {
            return switch (type) {
                case NE -> OpType.NE;
                case EQ -> OpType.EQ;
                case GE -> OpType.SGE;
                case GT -> OpType.SGT;
                case LE -> OpType.SLE;
                case LT -> OpType.SLT;
                default -> null;
            };
        } else if (cmpType == CmpType.FCMP) {
            return switch (type) {
                case NE -> OpType.ONE;
                case EQ -> OpType.OEQ;
                case GE -> OpType.OGE;
                case GT -> OpType.OGT;
                case LE -> OpType.OLE;
                case LT -> OpType.OLT;
                default -> null;
            };
        }
        return null;
    }

    public CmpType getCmpType() {
        return cmpType;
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
        return name + " = " + cmpType.toString().toLowerCase() + " " +
                opType.toString().toLowerCase() + " " + lhs.getType() + " " +
                lhs.getName() + ", " + rhs.getName();
    }
}
