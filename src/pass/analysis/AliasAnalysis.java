package pass.analysis;

import midend.llvm.IrValue;
import midend.llvm.Use;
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
     * <p>同一个 SSA 指针值 ⇒ 同一个地址，返回 true。
     * 两个不同的底座对象 ⇒ 一定不重叠，返回 false。其余一律 true。
     */
    public static boolean mayAlias(IrValue a, IrValue b) {
        if (a == b) {
            return true;
        }
        IrValue baseA = baseOf(a);
        IrValue baseB = baseOf(b);
        if (baseA == baseB) {
            return true;            // 同一个对象内的两个下标——不做下标层面的区分
        }
        return !isIdentified(baseA) || !isIdentified(baseB);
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
        for (Use use : address.getUses()) {
            IrValue user = (IrValue) use.getUser();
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