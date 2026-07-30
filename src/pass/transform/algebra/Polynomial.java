package pass.transform.algebra;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.type.IrTypeFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 整数表达式的多项式范式：{@code c₀ + Σ cᵢ·Termᵢ}，其中 {@code Term = Π vⱼ^eⱼ}。
 *
 * <p>设计与合法性论证见 {@code doc/plan/algebraic-normal-form.md}。要点：
 *
 * <ul>
 *   <li><b>为什么要换表示</b>：逐条局部规则是窥孔，只看相邻两层，
 *       {@code x*5*y*z/x/z} 这种跨五层的重排与约分永远够不着。
 *   <li><b>乘法约分依赖无溢出</b>：{@code (t*x)/x → t} 在回绕算术下不恒等，
 *       它成立的前提是有符号溢出为 UB。本项目已采纳该前提。
 *   <li><b>除以常量不能进系数</b>：{@code x/4*4 ≠ x}。常量除数只有在
 *       <b>所有系数与常数项都整除</b>时才落地，否则整个子树当叶子。
 *   <li><b>{@code %} 不进范式</b>：取模不满足任何结合/分配律，遇到就当叶子。
 * </ul>
 *
 * <p>本类<b>只有 {@link #rebuild} 会造指令</b>，且由 {@link AlgebraicSimplify}
 * 在 {@link #cost()} 确认有收益之后才调用。
 */
final class Polynomial {

    /** 乘法展开的项数上限——多项式相乘会指数膨胀，超了就放弃整棵树。 */
    private static final int MAX_TERMS = 8;

    /** 一个 Term 里指数之和的上限，防止 {@code x*x*x*…} 展开出一长串 mul。 */
    private static final int MAX_DEGREE = 4;

    /** {@code Π vⱼ^eⱼ}。空映射表示常数项 1。键按对象身份比较（`IrValue` 没有重写 equals）。 */
    private record Term(Map<IrValue, Integer> powers) {

        static final Term ONE = new Term(Map.of());

        boolean isOne() {
            return powers.isEmpty();
        }

        int degree() {
            int total = 0;
            for (int exponent : powers.values()) {
                total += exponent;
            }
            return total;
        }

        /** 两个 Term 相乘 = 指数相加。 */
        Term times(Term other) {
            Map<IrValue, Integer> merged = new LinkedHashMap<>(powers);
            other.powers.forEach((value, exponent) ->
                    merged.merge(value, exponent, Integer::sum));
            merged.values().removeIf(exponent -> exponent == 0);
            return new Term(merged);
        }

        /** {@code this / other}；除不尽（会出现负指数）返回 null。 */
        Term dividedBy(Term other) {
            Map<IrValue, Integer> result = new LinkedHashMap<>(powers);
            for (Map.Entry<IrValue, Integer> entry : other.powers.entrySet()) {
                int left = result.getOrDefault(entry.getKey(), 0) - entry.getValue();
                if (left < 0) {
                    return null;            // 负指数没法在 IR 里表达，放弃
                }
                if (left == 0) {
                    result.remove(entry.getKey());
                } else {
                    result.put(entry.getKey(), left);
                }
            }
            return new Term(result);
        }
    }

    private int constant;
    private final Map<Term, Integer> terms = new LinkedHashMap<>();

    private Polynomial(int constant) {
        this.constant = constant;
    }

    // ------------------------------------------------------------------ 拍平

    /**
     * 把一个值拍平成多项式。
     *
     * @param consumed 拍平过程中"走过"的指令——它们在重建后会失去使用者从而被 DCE 掉，
     *                 条数就是本次改写省下的原始代价。只走<b>单使用者</b>的指令：
     *                 有别的使用者说明它还得留着，拆开只是凭空多算一遍。
     * @return 拍平结果；遇到无法处理的形状（膨胀、除不尽）返回 null
     */
    static Polynomial of(IrValue value, Set<IrInstruction> consumed, boolean isRoot) {
        Integer literal = Constants.intOf(value);
        if (literal != null) {
            return new Polynomial(literal);
        }
        if (value instanceof BinaryOperator binary && binary.getType().isInt()
                && (isRoot || binary.getUses().size() == 1)) {
            Polynomial result = flattenBinary(binary, consumed);
            if (result != null) {
                consumed.add(binary);
                return result;
            }
        }
        return leaf(value);
    }

    private static Polynomial flattenBinary(BinaryOperator binary, Set<IrInstruction> consumed) {
        BinaryOperator.OpType op = binary.getOpType();
        if (op != BinaryOperator.OpType.ADD && op != BinaryOperator.OpType.SUB
                && op != BinaryOperator.OpType.MUL && op != BinaryOperator.OpType.SDIV) {
            return null;                    // SREM 及浮点：当叶子
        }
        Polynomial lhs = of(binary.getLhs(), consumed, false);
        Polynomial rhs = of(binary.getRhs(), consumed, false);
        if (lhs == null || rhs == null) {
            return null;
        }
        return switch (op) {
            case ADD -> lhs.addScaled(rhs, 1);
            case SUB -> lhs.addScaled(rhs, -1);
            case MUL -> lhs.times(rhs);
            default -> lhs.dividedBy(rhs);
        };
    }

    private static Polynomial leaf(IrValue value) {
        Polynomial result = new Polynomial(0);
        result.terms.put(new Term(Map.of(value, 1)), 1);
        return result;
    }

    // ------------------------------------------------------------------ 运算

    /** {@code this + factor * other}，就地累加到 this 上。合并同类项就发生在这里。 */
    private Polynomial addScaled(Polynomial other, int factor) {
        constant += factor * other.constant;
        other.terms.forEach((term, coefficient) ->
                terms.merge(term, factor * coefficient, Integer::sum));
        terms.values().removeIf(coefficient -> coefficient == 0);
        return terms.size() > MAX_TERMS ? null : this;
    }

    private Polynomial times(Polynomial other) {
        Polynomial result = new Polynomial(constant * other.constant);
        if (!accumulateProducts(result, terms, other.constant)
                || !accumulateProducts(result, other.terms, constant)) {
            return null;
        }
        for (Map.Entry<Term, Integer> left : terms.entrySet()) {
            for (Map.Entry<Term, Integer> right : other.terms.entrySet()) {
                Term product = left.getKey().times(right.getKey());
                if (product.degree() > MAX_DEGREE) {
                    return null;
                }
                result.terms.merge(product, left.getValue() * right.getValue(), Integer::sum);
            }
        }
        result.terms.values().removeIf(coefficient -> coefficient == 0);
        return result.terms.size() > MAX_TERMS ? null : result;
    }

    /** 把 {@code scale * 每一项} 累加进 result（多项式乘法里"常数 × 另一侧各项"那部分）。 */
    private static boolean accumulateProducts(Polynomial result, Map<Term, Integer> source,
                                              int scale) {
        if (scale == 0) {
            return true;
        }
        source.forEach((term, coefficient) -> result.terms.merge(term, scale * coefficient,
                Integer::sum));
        return result.terms.size() <= MAX_TERMS;
    }

    /**
     * 整数除法。两种情形能落地，其余一律放弃（整个子树退回成叶子）：
     * <ul>
     *   <li>除数是<b>纯常量</b> {@code d}：所有系数与常数项都能被 {@code d} 整除才行——
     *       {@code (x*6)/4} 不行，{@code (x*4+8)/4} 行。
     *   <li>除数是<b>单项</b>：被除数也必须是单项，指数相减不能出负数。
     *       {@code x*5*y*z/x} → {@code 5*y*z}。<b>这一步依赖无溢出假设。</b>
     * </ul>
     */
    private Polynomial dividedBy(Polynomial divisor) {
        if (divisor.terms.isEmpty()) {
            int d = divisor.constant;
            if (d == 0 || constant % d != 0) {
                return null;
            }
            Polynomial result = new Polynomial(constant / d);
            for (Map.Entry<Term, Integer> entry : terms.entrySet()) {
                if (entry.getValue() % d != 0) {
                    return null;
                }
                result.terms.put(entry.getKey(), entry.getValue() / d);
            }
            return result;
        }
        if (divisor.terms.size() != 1 || divisor.constant != 0
                || terms.size() != 1 || constant != 0) {
            return null;
        }
        Map.Entry<Term, Integer> top = terms.entrySet().iterator().next();
        Map.Entry<Term, Integer> bottom = divisor.terms.entrySet().iterator().next();
        if (top.getValue() % bottom.getValue() != 0) {
            return null;
        }
        Term quotient = top.getKey().dividedBy(bottom.getKey());
        if (quotient == null) {
            return null;
        }
        Polynomial result = new Polynomial(0);
        int coefficient = top.getValue() / bottom.getValue();
        if (quotient.isOne()) {
            result.constant = coefficient;
        } else {
            result.terms.put(quotient, coefficient);
        }
        return result;
    }

    // ------------------------------------------------------------------ 重建

    /** 重建需要多少条指令。与 {@code consumed.size()} 比较即可判断划不划算。 */
    int cost() {
        int total = 0;
        for (Map.Entry<Term, Integer> entry : terms.entrySet()) {
            total += entry.getKey().degree() - 1;            // 连乘
            if (Math.abs(entry.getValue()) != 1) {
                total++;                                     // 乘系数
            }
        }
        total += Math.max(0, terms.size() - 1);              // 各项求和
        if (constant != 0 && !terms.isEmpty()) {
            total++;
        }
        return total;
    }

    /**
     * 把范式重建成指令，插在 {@code at} 之前。
     *
     * <p>求和用<b>平衡树</b>而不是左倾链：条数一样，但依赖链从 {@code O(n)} 缩到
     * {@code O(log n)}，乱序核能并行发射。
     */
    IrValue rebuild(IrInstruction at) {
        if (terms.isEmpty()) {
            return IrIntValue.of(constant);
        }
        List<IrValue> positive = new ArrayList<>();
        List<IrValue> negative = new ArrayList<>();
        terms.forEach((term, coefficient) -> {
            IrValue product = buildTerm(at, term, Math.abs(coefficient));
            (coefficient > 0 ? positive : negative).add(product);
        });

        IrValue result;
        if (positive.isEmpty()) {
            result = emit(at, BinaryOperator.OpType.SUB, IrIntValue.of(constant),
                    balancedSum(at, negative));
            return result;
        }
        result = balancedSum(at, positive);
        if (!negative.isEmpty()) {
            result = emit(at, BinaryOperator.OpType.SUB, result, balancedSum(at, negative));
        }
        if (constant != 0) {
            result = emit(at, BinaryOperator.OpType.ADD, result, IrIntValue.of(constant));
        }
        return result;
    }

    private static IrValue buildTerm(IrInstruction at, Term term, int coefficient) {
        IrValue product = null;
        for (Map.Entry<IrValue, Integer> factor : term.powers().entrySet()) {
            for (int i = 0; i < factor.getValue(); i++) {
                product = product == null ? factor.getKey()
                        : emit(at, BinaryOperator.OpType.MUL, product, factor.getKey());
            }
        }
        if (product == null) {
            return IrIntValue.of(coefficient);
        }
        return coefficient == 1 ? product
                : emit(at, BinaryOperator.OpType.MUL, product, IrIntValue.of(coefficient));
    }

    /** 两两配对求和，得到一棵平衡树。 */
    private static IrValue balancedSum(IrInstruction at, List<IrValue> values) {
        List<IrValue> level = values;
        while (level.size() > 1) {
            List<IrValue> next = new ArrayList<>((level.size() + 1) / 2);
            for (int i = 0; i + 1 < level.size(); i += 2) {
                next.add(emit(at, BinaryOperator.OpType.ADD, level.get(i), level.get(i + 1)));
            }
            if (level.size() % 2 == 1) {
                next.add(level.getLast());
            }
            level = next;
        }
        return level.getFirst();
    }

    private static IrValue emit(IrInstruction at, BinaryOperator.OpType op,
                                IrValue lhs, IrValue rhs) {
        BinaryOperator created = new BinaryOperator(NameAllocator.getInstance().getLocalName(),
                IrTypeFactory.getIntType(), op, lhs, rhs);
        at.getBlock().insertBefore(at, created);
        return created;
    }
}