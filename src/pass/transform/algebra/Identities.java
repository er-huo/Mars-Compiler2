package pass.transform.algebra;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrBoolValue;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;

/**
 * 恒等式与规范化——<b>只让 IR 变小或不变，一条指令都不新建</b>。
 *
 * <p>这条不变式是本子系统的分界线（见 {@code doc/plan/algebraic-normal-form.md} §8.2）：
 * 因为无条件划算、不需要任何收益判断，这些规则被放在 SCCP 的不动点循环里，
 * 在流水线的<b>每一处</b> SCCP 上跑，接得住内联 / LICM / LSR 之后新冒出来的形状。
 * 反过来，「会新建指令」的那些（同类项合并、公因子提取、约分）全部交给
 * {@link Polynomial}——那里才有判断划不划算所需的整棵表达式树。
 *
 * <p>不设 UB 守卫：{@code x/x → 1}、{@code x%x → 0} 里 {@code x == 0} 本就是 UB，
 * 编译器有权假定它不发生。
 */
public final class Identities {

    private Identities() {
    }

    // ------------------------------------------------------------------ 恒等式

    /**
     * @return 与这条指令等价的、<b>已经存在</b>的值；没有就返回 null
     */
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
            // 浮点：同样只放行「返回已有值 / 常量」的，一条指令都不新建。
            // 不设 ±0 / NaN / Inf 守卫——见 doc/plan/constant-folding-survey.md §4.5。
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

    // ---------------------------------------------------------------- 规范化

    /**
     * 把常量一律挪到<b>右</b>操作数。
     *
     * <pre>
     *   'a + x → x + 'a      'a * x → x * 'a      （浮点 fadd / fmul 同理）
     *   'a &lt; x → x &gt; 'a      'a == x → x == 'a    （比较**同时翻转谓词**）
     * </pre>
     *
     * <p>本身不消除任何指令，是**给别的规则喂料**：上面的恒等式与
     * {@link Polynomial} 的拍平都按「常量在右」写，不先规范化，`1 + x` 这种写法就白白漏掉。
     *
     * <p>两侧都是常量时不换——那归 {@link Constants#fold} 管，在这里动手会来回拉锯。
     *
     * <p>顺带做 {@link Comparisons} 的比较式强度削减——它同样是纯粹的就地改写，
     * 把 {@code sdiv} / {@code srem} 从比较里挪走。
     *
     * @return 是否改写了这条指令
     */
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

    // ------------------------------------------------------------------ 小工具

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