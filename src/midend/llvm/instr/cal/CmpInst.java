package midend.llvm.instr.cal;

import frontend.lexer.TokenType;
import midend.llvm.IrValue;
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

    public CmpInst(String name, TokenType type, IrValue lhs, IrValue rhs) {
        super(IrTypeFactory.getBoolType(), name);
        addOperand(lhs);
        addOperand(rhs);
        cmpType = lhs.getType().isFloat() ? CmpType.FCMP : CmpType.ICMP;
        opType = getOpType(type);
    }

    public CmpInst(String name, CmpType cmpType, OpType opType, IrValue lhs, IrValue rhs) {
        super(IrTypeFactory.getBoolType(), name);
        addOperand(lhs);
        addOperand(rhs);
        this.cmpType = cmpType;
        this.opType = opType;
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

    /**
     * 改写谓词。<b>只给规范化用</b>：交换两个操作数时必须同时把谓词翻个个儿
     * （{@code 'a < x} 交换成 {@code x > 'a}），两者是一次原子改写的两半。
     * 单独调用它就是把比较改成了另一个意思。
     */
    public void setOpType(OpType opType) {
        this.opType = opType;
    }

    public IrValue getLhs() {
        return getOperand(0);
    }

    public IrValue getRhs() {
        return getOperand(1);
    }

    @Override
    public String toString() {
        return name + " = " + cmpType.toString().toLowerCase() + " " +
                opType.toString().toLowerCase() + " " + getLhs().getType() + " " +
                getLhs().getName() + ", " + getRhs().getName();
    }
}
