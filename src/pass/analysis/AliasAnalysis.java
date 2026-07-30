package pass.analysis;

import midend.llvm.IrValue;
import midend.llvm.Use;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;

import java.util.HashMap;
import java.util.Map;

public final class AliasAnalysis {

    private final Map<IrValue, Boolean> escaped = new HashMap<>();

    private final Map<IrValue, Boolean> readOnly = new HashMap<>();

    /** 沿 GEP 链回溯到底座；不是 GEP 就是它自己。 */
    public static IrValue baseOf(IrValue pointer) {
        IrValue current = pointer;
        while (current instanceof GepInst gep) {
            current = gep.getPointer();
        }
        return current;
    }

    /** 身份在编译期确定的对象：alloca 与全局变量。形参指针不算。 */
    public static boolean isIdentified(IrValue base) {
        return base instanceof AllocaInst || base instanceof IrGlobalValue;
    }

    /**
     * 两个指针可能指向同一块内存吗？<b>只在能证明不冲突时返回 false</b>。
     *
     * <p>三条判据，从便宜到贵：
     * <ol>
     *   <li>同一个 SSA 指针值 ⇒ 同一个地址；
     *   <li><b>底座不同</b>：只要能确定它们是两个不同的对象就不重叠。
     *       "能确定"有两种——两边都是身份明确的对象（alloca / 全局），
     *       或者<b>其中一边是没逃逸出本函数的 alloca</b>（外界根本拿不到它的地址，
     *       形参也好、别的全局也好，都够不到它）；
     *   <li><b>底座相同</b>：两边的下标都能算出常量偏移且<b>偏移不同</b> ⇒ 不重叠。
     *       {@code a[0]} 与 {@code a[1]}、{@code a[i]} 与 {@code a[i]} 之外的常量下标
     *       都靠这条区分开。
     * </ol>
     *
     * <p>第 3 条是 GVN 的 store→load 转发、LICM 的 load 外提、DSE 能不能跨过
     * "同一个数组的另一个下标"的关键——没有它，对 {@code a} 任何一处的写都会
     * 把 {@code a} 上所有缓存的读全部作废。
     */
    public boolean mayAlias(IrValue a, IrValue b) {
        if (a == b) {
            return true;
        }
        IrValue baseA = baseOf(a);
        IrValue baseB = baseOf(b);
        if (baseA != baseB) {
            return !(isIdentified(baseA) && isIdentified(baseB))
                    && !isUnescapedLocal(baseA) && !isUnescapedLocal(baseB);
        }
        Offset offsetA = offsetOf(a);
        Offset offsetB = offsetOf(b);
        return offsetA == null || offsetB == null || !offsetA.provablyApartFrom(offsetB);
    }

    /**
     * 地址相对底座的偏移，拆成<b>符号部分 + 常数部分</b>：
     * {@code a[i+1]} 是 {@code {i: 1} + 1}，{@code a[i]} 是 {@code {i: 1} + 0}。
     *
     * <p>符号部分完全相同、常数部分不同 ⇒ 两个地址一定差了那个常数 ⇒ <b>不重叠</b>。
     * 这正是循环里最常见的形状（{@code a[i]} 与 {@code a[i-1]}、
     * {@code a[i]} 与 {@code a[i+1]}），只比常量下标那条判据管用得多。
     */
    private record Offset(Map<IrValue, Integer> symbolic, int constant) {

        boolean provablyApartFrom(Offset other) {
            return symbolic.equals(other.symbolic) && constant != other.constant;
        }
    }

    private static Offset offsetOf(IrValue pointer) {
        Map<IrValue, Integer> symbolic = new HashMap<>();
        int[] constant = {0};
        boolean understood = ConstantMemory.walkIndices(pointer, (index, stride) -> {
            // 下标本身可能还是 `X + c` 的形状——把那个 c 也并进常数部分
            IrValue symbol = index;
            int addend = 0;
            Integer literal = literalOf(index);
            if (literal != null) {
                symbol = null;
                addend = literal;
            } else if (index instanceof BinaryOperator add
                    && add.getOpType() == BinaryOperator.OpType.ADD
                    && literalOf(add.getRhs()) != null) {
                symbol = add.getLhs();
                addend = literalOf(add.getRhs());
            }
            constant[0] += addend * stride;
            if (symbol != null) {
                symbolic.merge(symbol, stride, Integer::sum);
            }
            return true;
        });
        if (!understood) {
            return null;
        }
        symbolic.values().removeIf(stride -> stride == 0);
        return new Offset(symbolic, constant[0]);
    }

    /** 地址从没流出过本函数的 alloca    /** 地址从没流出过本函数的 alloca——外界不可能持有指向它的指针。 */
    private boolean isUnescapedLocal(IrValue base) {
        return base instanceof AllocaInst && !escapes(base);
    }

    /** 只认 IR 里写死的字面量；查格是 SCCP 的事。 */
    private static Integer literalOf(IrValue value) {
        return value instanceof IrIntValue constant ? constant.getValue() : null;
    }

    /**
     * 这个指针指向的内存，可能被一次函数调用改动吗？
     *
     * <p>只有「底座是**没逃逸出本函数**的 alloca」才是否定的。全局变量、形参指针、
     * 以及地址流出去过的 alloca，都必须保守假设会被改。
     */
    public boolean mayBeModifiedByCall(IrValue pointer) {
        IrValue base = baseOf(pointer);
        return !(base instanceof AllocaInst) || escapes(base);
    }

    public boolean isReadOnly(IrValue pointer) {
        IrValue base = baseOf(pointer);
        if (!isIdentified(base)) {
            return false;
        }
        Boolean known = readOnly.get(base);
        if (known != null) {
            return known;
        }
        readOnly.put(base, false);          // 递归保护：先按「写过」算
        boolean result = neverWritten(base);
        readOnly.put(base, result);
        return result;
    }

    private boolean neverWritten(IrValue address) {
        for (Use use: address.getUses()) {
            IrValue user = use.getUser();
            if (user instanceof GepInst gep) {
                if (!neverWritten(gep)) {
                    return false;
                }
            } else if (user instanceof LoadInst load) {
                if (load.getPointer() != address) {
                    return false;
                }
            } else {
                return false;               // store、call 实参、以及一切没建模的用法
            }
        }
        return true;
    }

    /**
     * 地址是否流出过本函数：被当作实参传走、或被 {@code store} 进内存。
     * 只作为 {@code load} 的指针或 GEP 的底座不算逃逸。
     */
    private boolean escapes(IrValue address) {
        Boolean known = escaped.get(address);
        if (known != null) {
            return known;
        }
        escaped.put(address, true);         // 递归保护：环形引用先按逃逸算
        boolean result = false;
        for (Use use : address.getUses()) {
            IrValue user = (IrValue) use.getUser();
            if (user instanceof GepInst gep) {
                result = escapes(gep);      // 派生地址逃逸 = 底座逃逸
            } else if (user instanceof LoadInst load) {
                result = load.getPointer() != address;
            } else if (user instanceof StoreInst store) {
                result = store.getValue() == address;   // 把地址本身存进内存才算逃逸
            } else {
                result = true;              // call 实参、返回值、以及一切没建模的用法
            }
            if (result) {
                break;
            }
        }
        escaped.put(address, result);
        return result;
    }
}