package pass.transform.algebra;

import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;

final class Comparisons {

    private Comparisons() {
    }

    static boolean reduce(CmpInst cmp) {
        if (cmp.getCmpType() != CmpInst.CmpType.ICMP) {
            return false;
        }
        Integer bound = Constants.intOf(cmp.getRhs());
        if (bound == null || !(cmp.getLhs() instanceof BinaryOperator arithmetic)
                || arithmetic.getUses().size() != 1) {
            return false;
        }
        Integer constant = Constants.intOf(arithmetic.getRhs());
        if (constant == null) {
            return false;
        }
        int b = bound;
        int a = constant;
        IrValue x = arithmetic.getLhs();
        return switch (arithmetic.getOpType()) {
            case ADD -> rewrite(cmp, x, b - a);
            case SUB -> rewrite(cmp, x, b + a);
            case MUL -> reduceMultiply(cmp, x, a, b);
            case SDIV -> reduceDivide(cmp, x, a, b);
            case SREM -> reduceRemainder(cmp, a, b);
            default -> false;
        };
    }

    /** {@code (x*a) PRED b}。 */
    private static boolean reduceMultiply(CmpInst cmp, IrValue x, int a, int b) {
        if (a == 0) {
            return false;                       // 归 Identities 的 x*0 管
        }
        if (cmp.getOpType() == CmpInst.OpType.EQ || cmp.getOpType() == CmpInst.OpType.NE) {
            if (b % a != 0) {
                // a 的倍数里没有 b，等号永远不成立
                return replaceWithConstant(cmp, cmp.getOpType() == CmpInst.OpType.NE);
            }
            return rewrite(cmp, x, b / a);
        }
        if (a <= 0) {
            return false;                       // 负乘数要翻转不等号方向，收益不值这个风险
        }
        // a > 0 时乘 a 保序：x*a < b ⇔ x < ceil(b/a)，其余谓词同理
        return switch (cmp.getOpType()) {
            case SLT -> rewrite(cmp, x, ceilDiv(b, a));         // x*a <  b ⇔ x <  ⌈b/a⌉
            case SGE -> rewrite(cmp, x, ceilDiv(b, a));         // x*a >= b ⇔ x >= ⌈b/a⌉
            case SLE -> rewrite(cmp, x, Math.floorDiv(b, a));   // x*a <= b ⇔ x <= ⌊b/a⌋
            case SGT -> rewrite(cmp, x, Math.floorDiv(b, a));   // x*a >  b ⇔ x >  ⌊b/a⌋
            default -> false;
        };
    }

    private static boolean reduceDivide(CmpInst cmp, IrValue x, int a, int b) {
        if (a <= 0 || b <= 0) {
            return false;
        }
        long scaled = (long) b * a;
        if (scaled != (int) scaled) {
            return false;                       // 乘回去溢出了，等价不再成立
        }
        return switch (cmp.getOpType()) {
            case SLT -> rewrite(cmp, x, (int) scaled);          // x/a <  b ⇔ x <  b*a
            case SGE -> rewrite(cmp, x, (int) scaled);          // x/a >= b ⇔ x >= b*a
            default -> false;
        };
    }

    /**
     * {@code (x%a) == b}：余数落在 {@code (-|a|, |a|)} 里，{@code b} 在这个开区间之外
     * 就永远不相等。
     */
    private static boolean reduceRemainder(CmpInst cmp, int a, int b) {
        if (a == 0 || Math.abs(a) == Integer.MIN_VALUE) {
            return false;
        }
        if (Math.abs(b) < Math.abs(a)) {
            return false;                       // 落在可能的范围内，说明不了什么
        }
        return switch (cmp.getOpType()) {
            case EQ -> replaceWithConstant(cmp, false);
            case NE -> replaceWithConstant(cmp, true);
            default -> false;
        };
    }

    /** 把比较改成 {@code x PRED bound}，谓词不变。 */
    private static boolean rewrite(CmpInst cmp, IrValue x, int bound) {
        cmp.setOperand(0, x);
        cmp.setOperand(1, IrIntValue.of(bound));
        return true;
    }

    /**
     * 结果恒定：改写成 {@code 0 == 0}（恒真）或 {@code 0 != 0}（恒假），让 {@link Constants#fold}
     * 下一轮把它折成常量。这样这里就不必自己造常量、也不必动 use 链。
     */
    private static boolean replaceWithConstant(CmpInst cmp, boolean value) {
        cmp.setOperand(0, IrIntValue.of(0));
        cmp.setOperand(1, IrIntValue.of(0));
        cmp.setOpType(value ? CmpInst.OpType.EQ : CmpInst.OpType.NE);
        return true;
    }

    /** 向上取整的除法（{@code a > 0}）。 */
    private static int ceilDiv(int b, int a) {
        return -Math.floorDiv(-b, a);
    }
}