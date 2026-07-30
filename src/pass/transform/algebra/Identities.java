package pass.transform.algebra;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrBoolValue;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;

public final class Identities {

    private Identities() {
    }

    public static IrValue simplify(IrInstruction instruction) {
        if (instruction instanceof BinaryOperator binary) {
            return simplifyBinary(binary);
        }
        if (instruction instanceof CmpInst cmp) {
            return simplifyCmp(cmp);
        }
        return null;
    }

    private static IrValue simplifyBinary(BinaryOperator binary) {
        IrValue lhs = binary.getLhs();
        IrValue rhs = binary.getRhs();
        Integer a = Constants.intOf(lhs);
        Integer b = Constants.intOf(rhs);
        return switch (binary.getOpType()) {
            case ADD -> {
                if (is(b, 0)) yield lhs;
                if (is(a, 0)) yield rhs;
                yield cancelInAdd(lhs, rhs);
            }
            case SUB -> {
                if (is(b, 0)) yield lhs;
                if (lhs == rhs) yield IrIntValue.of(0);
                yield cancelInSub(lhs, rhs);
            }
            case MUL -> {
                if (is(b, 1)) yield lhs;
                if (is(a, 1)) yield rhs;
                yield is(b, 0) || is(a, 0) ? IrIntValue.of(0) : null;
            }
            case SDIV -> {
                if (is(b, 1)) yield lhs;
                yield lhs == rhs ? IrIntValue.of(1) : null;         // x/x（x==0 是 UB）
            }
            case SREM -> {
                if (is(b, 1) || is(b, -1)) yield IrIntValue.of(0);
                yield lhs == rhs ? IrIntValue.of(0) : null;         // x%x
            }
            case AND -> {
                if (is(b, -1)) yield lhs;                           // x & ~0
                if (is(a, -1)) yield rhs;
                if (is(b, 0) || is(a, 0)) yield IrIntValue.of(0);
                yield lhs == rhs ? lhs : null;                      // x & x
            }
            case OR -> {
                if (is(b, 0)) yield lhs;
                if (is(a, 0)) yield rhs;
                if (is(b, -1) || is(a, -1)) yield IrIntValue.of(-1);
                yield lhs == rhs ? lhs : null;                      // x | x
            }
            case FMUL -> {
                if (isOne(rhs)) yield lhs;
                if (isOne(lhs)) yield rhs;
                yield isZero(rhs) || isZero(lhs) ? IrFloatValue.of(0.0f) : null;
            }
            case FDIV -> {
                if (isOne(rhs)) yield lhs;
                yield lhs == rhs ? IrFloatValue.of(1.0f) : null;
            }
            case FADD -> {
                if (isZero(rhs)) yield lhs;
                yield isZero(lhs) ? rhs : null;
            }
            case FSUB -> {
                if (isZero(rhs)) yield lhs;
                yield lhs == rhs ? IrFloatValue.of(0.0f) : null;
            }
            default -> null;
        };
    }

    /** {@code x + (y - x) → y}，两个方向都试。 */
    private static IrValue cancelInAdd(IrValue lhs, IrValue rhs) {
        IrValue result = subtrahendMatches(rhs, lhs);
        return result != null ? result : subtrahendMatches(lhs, rhs);
    }

    private static IrValue subtrahendMatches(IrValue candidate, IrValue x) {
        return candidate instanceof BinaryOperator sub
                && sub.getOpType() == BinaryOperator.OpType.SUB
                && sub.getRhs() == x ? sub.getLhs() : null;
    }

    /** {@code (x+y)-x → y}、{@code (x+y)-y → x}、{@code x-(x-y) → y}。 */
    private static IrValue cancelInSub(IrValue lhs, IrValue rhs) {
        if (lhs instanceof BinaryOperator sum && sum.getOpType() == BinaryOperator.OpType.ADD) {
            if (sum.getLhs() == rhs) {
                return sum.getRhs();
            }
            if (sum.getRhs() == rhs) {
                return sum.getLhs();
            }
        }
        if (rhs instanceof BinaryOperator inner
                && inner.getOpType() == BinaryOperator.OpType.SUB && inner.getLhs() == lhs) {
            return inner.getRhs();
        }
        return null;
    }

    /** 两侧是同一个 SSA 值时，比较的结果是定的（浮点也一样，不设 NaN 守卫）。 */
    private static IrValue simplifyCmp(CmpInst cmp) {
        if (cmp.getLhs() != cmp.getRhs()) {
            return null;
        }
        return switch (cmp.getOpType()) {
            case EQ, SLE, SGE, OEQ, OLE, OGE -> IrBoolValue.of(1);
            case NE, SLT, SGT, ONE, OLT, OGT -> IrBoolValue.of(0);
        };
    }

    public static boolean canonicalize(IrInstruction instruction) {
        if (instruction instanceof CmpInst compare && Comparisons.reduce(compare)) {
            return true;
        }
        if (instruction instanceof BinaryOperator binary) {
            if (!isCommutative(binary.getOpType())
                    || !worthSwapping(binary.getLhs(), binary.getRhs())) {
                return false;
            }
            swap(binary);
            return true;
        }
        if (instruction instanceof CmpInst cmp) {
            if (!worthSwapping(cmp.getLhs(), cmp.getRhs())) {
                return false;
            }
            swap(cmp);
            cmp.setOpType(mirrored(cmp.getOpType()));
            return true;
        }
        return false;
    }

    private static boolean worthSwapping(IrValue lhs, IrValue rhs) {
        return lhs instanceof IrConstant && !(rhs instanceof IrConstant);
    }

    private static void swap(IrInstruction instruction) {
        IrValue lhs = instruction.getOperand(0);
        IrValue rhs = instruction.getOperand(1);
        instruction.setOperand(0, rhs);
        instruction.setOperand(1, lhs);
    }

    private static boolean isCommutative(BinaryOperator.OpType op) {
        return op == BinaryOperator.OpType.ADD || op == BinaryOperator.OpType.MUL
                || op == BinaryOperator.OpType.AND || op == BinaryOperator.OpType.OR
                || op == BinaryOperator.OpType.FADD || op == BinaryOperator.OpType.FMUL;
    }

    /** 交换两侧后等价的谓词：{@code a < b} ⇔ {@code b > a}。相等/不等自身对称。 */
    private static CmpInst.OpType mirrored(CmpInst.OpType op) {
        return switch (op) {
            case SLT -> CmpInst.OpType.SGT;
            case SGT -> CmpInst.OpType.SLT;
            case SLE -> CmpInst.OpType.SGE;
            case SGE -> CmpInst.OpType.SLE;
            case OLT -> CmpInst.OpType.OGT;
            case OGT -> CmpInst.OpType.OLT;
            case OLE -> CmpInst.OpType.OGE;
            case OGE -> CmpInst.OpType.OLE;
            case EQ, NE, OEQ, ONE -> op;
        };
    }


    private static boolean is(Integer value, int expected) {
        return value != null && value == expected;
    }

    private static boolean isOne(IrValue value) {
        Float f = Constants.floatOf(value);
        return f != null && f == 1.0f;
    }

    private static boolean isZero(IrValue value) {
        Float f = Constants.floatOf(value);
        return f != null && f == 0.0f;
    }
}