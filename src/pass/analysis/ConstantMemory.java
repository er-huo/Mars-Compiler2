package pass.analysis;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.type.IrType;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;

import java.util.ArrayList;
import java.util.function.BiPredicate;
import java.util.function.Function;

public final class ConstantMemory {

    private ConstantMemory() {
    }

    /**
     * 沿 GEP 链遍历每一个下标，把 <b>(下标值, 它的步长)</b> 交给 {@code visit}。
     * 步长的单位是<b>标量元素</b>：{@code a[i][j]} 里 {@code i} 的步长是一行的元素数。
     *
     * <p>用「展平的元素步长」而不是按维度的下标数组，这块逻辑才与 {@code GepSplit}
     * 拆没拆开无关——{@code gep @g, 0, i, j} 和拆开的两条链走出来是同一组 (下标, 步长)。
     *
     * <p>这是地址算术的<b>唯一真相处</b>：SCCP 用它算"读的是初始值里第几个元素"，
     * {@link AliasAnalysis} 用它算"两个地址差多少"。
     *
     * @return 形状能不能看懂；{@code visit} 返回 false 也会让它提前返回 false
     */
    public static boolean walkIndices(IrValue pointer, BiPredicate<IrValue, Integer> visit) {
        IrValue current = pointer;
        while (current instanceof GepInst gep) {
            IrType stepped = ((IrPointerType) gep.getPointer().getType()).getReferenceType();
            ArrayList<IrValue> indices = gep.getIndex();
            for (int i = 0; i < indices.size(); i++) {
                if (i > 0 || gep.hasLeadingZero()) {
                    // 带前导 0 的下标逐层步进数组维度
                    if (!(stepped instanceof IrArrayType array)) {
                        return false;
                    }
                    stepped = array.getElementType();
                }
                // 不带前导 0 时第一个下标是**指针算术**：步长是整个被指类型，类型不变
                if (!visit.test(indices.get(i), scalarCount(stepped))) {
                    return false;
                }
            }
            current = gep.getPointer();
        }
        return true;
    }

    /**
     * 地址相对底座的<b>展平元素序号</b>；任一下标解析不出常量就返回 null。
     *
     * <p>{@code resolve} 由调用方决定下标怎么解析：SCCP 查<b>格</b>
     * （{@code add %d,1} 在 IR 里是指令、在格里可能已是常量 3）。
     */
    public static Integer flatOffset(IrValue pointer, Function<IrValue, Integer> resolve) {
        int[] flat = {0};
        boolean ok = walkIndices(pointer, (index, stride) -> {
            Integer value = resolve.apply(index);
            if (value == null) {
                return false;
            }
            flat[0] += value * stride;
            return true;
        });
        return ok ? flat[0] : null;
    }

    /** 一个类型里有多少个标量元素。{@code [2 x [3 x i32]]} → 6，{@code i32} → 1。 */
    public static int scalarCount(IrType type) {
        int count = 1;
        IrType current = type;
        while (current instanceof IrArrayType array) {
            count *= array.getLen();
            current = array.getElementType();
        }
        return count;
    }

    public static IrConstant elementAt(IrConstant initializer, IrType type, int flat) {
        if (flat < 0) {
            return null;
        }
        IrConstant current = initializer;
        IrType currentType = type;
        int offset = flat;
        while (currentType instanceof IrArrayType array) {
            int perElement = scalarCount(array.getElementType());
            int index = offset / perElement;
            offset %= perElement;
            if (index >= array.getLen()) {
                return null;
            }
            if (!(current instanceof IrArrayValue values)
                    || index >= values.getValues().size()) {
                return zeroOf(array.getElementType());
            }
            current = values.getValues().get(index);
            currentType = array.getElementType();
        }
        return current;
    }

    private static IrConstant zeroOf(IrType type) {
        IrType current = type;
        while (current instanceof IrArrayType array) {
            current = array.getElementType();
        }
        return current.zero();
    }
}