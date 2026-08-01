package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.Use;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;
import pass.analysis.ConstantMemory;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 标量替换聚合体（SROA）：把局部数组按元素拆成一堆标量 {@code alloca}，
 * 交给 {@link Mem2Reg} 提升成 SSA 值。
 *
 * <p>数组一旦拆成标量，它的元素就不再是"内存"而是"值"——
 * 常量传播、GVN、死代码消除全都能作用在上面，
 * 而这些分析对着一块 {@code alloca [8 x i32]} 是完全无能为力的。
 *
 * <h3>命中判据（fail-closed，缺一不可）</h3>
 * <ol>
 *   <li><b>入口块的数组 alloca</b>——{@code Mem2Reg} 只认入口块，拆出来的标量也得在那儿；
 *   <li><b>不逃逸</b>：所有 use 只能是 GEP、或者以它为指针的 load/store。
 *       当过实参、被 store 进内存、或任何没建模的用法，一律放弃；
 *   <li><b>每一处访问的下标都是常量</b>——只要有一处是变量下标，
 *       就不知道它碰的是哪个元素，整个数组放弃；
 *   <li>元素数 ≤ {@value #MAX_ELEMENTS}。
 * </ol>
 *
 * <p>第 3 条正是 {@code DeclVisitor} 把小数组初始化<b>摊成直线 store</b> 的原因：
 * 一个下标是变量的置零循环会让整个数组卡在这一条上。
 */
public class ScalarReplacement extends TransformPass {

    /**
     * 拆出来的每个元素都会变成一个 SSA 值，太多会把寄存器压力顶穿
     * （本项目里寄存器压力是反复出现的敌人）。取 64 是个保守的起点。
     */
    private static final int MAX_ELEMENTS = 64;

    public ScalarReplacement(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            IrBlock entry = function.getBlocks().getFirst();
            for (IrInstruction instr : new ArrayList<>(entry.getInstructions())) {
                if (instr instanceof AllocaInst alloca
                        && alloca.getAllocateType() instanceof IrArrayType arrayType) {
                    changed |= split(alloca, arrayType, entry);
                }
            }
        }
        return changed;
    }

    private static boolean split(AllocaInst alloca, IrArrayType arrayType, IrBlock entry) {
        if (ConstantMemory.scalarCount(arrayType) > MAX_ELEMENTS) {
            return false;
        }
        List<IrInstruction> accesses = new ArrayList<>();
        if (!collectAccesses(alloca, accesses)) {
            return false;
        }
        // 先把每一处的元素序号都算出来；有一处算不出就整个放弃，不做半拉子替换
        Map<IrInstruction, Integer> offsets = new LinkedHashMap<>();
        for (IrInstruction access : accesses) {
            Integer offset = ConstantMemory.flatOffset(pointerOf(access),
                    ScalarReplacement::literalOf);
            if (offset == null || offset < 0 || offset >= ConstantMemory.scalarCount(arrayType)) {
                return false;
            }
            offsets.put(access, offset);
        }

        IrType scalarType = scalarTypeOf(arrayType);
        Map<Integer, AllocaInst> scalars = new LinkedHashMap<>();
        for (Map.Entry<IrInstruction, Integer> entry1 : offsets.entrySet()) {
            AllocaInst scalar = scalars.computeIfAbsent(entry1.getValue(),
                    key -> newScalar(scalarType, entry1.getKey(), entry));
            entry1.getKey().setOperand(pointerIndexOf(entry1.getKey()), scalar);
        }
        discardDeadGeps(alloca);
        alloca.removeFromBlock();
        return true;
    }

    /**
     * 收集这个 alloca 上的全部访问；只要遇到一处没建模的用法就返回 false。
     *
     * <p>这里同时完成了"不逃逸"的检查——**没有单独的逃逸判定**：
     * 能走到这里的用法只有 GEP 与 load/store 的指针位，
     * 而这两者都不会让地址流出函数。
     */
    private static boolean collectAccesses(IrValue address, List<IrInstruction> accesses) {
        for (Use use : address.getUses()) {
            if (!(use.getUser() instanceof IrInstruction user)) {
                return false;
            }
            if (user instanceof GepInst gep) {
                if (!collectAccesses(gep, accesses)) {
                    return false;
                }
            } else if (user instanceof LoadInst load && load.getPointer() == address) {
                accesses.add(load);
            } else if (user instanceof StoreInst store && store.getAddr() == address) {
                accesses.add(store);
            } else {
                return false;       // 当实参传走、被 store 进内存、以及一切没建模的用法
            }
        }
        return true;
    }

    private static AllocaInst newScalar(IrType scalarType, IrInstruction near, IrBlock entry) {
        AllocaInst scalar = new AllocaInst(scalarType, NameAllocator.getInstance().getLocalName());
        entry.linkAtHead(scalar);
        return scalar;
    }

    /** 访问改指向标量之后，原来那些 GEP 就没人用了；逆序删掉。 */
    private static void discardDeadGeps(IrValue address) {
        for (Use use : new ArrayList<>(address.getUses())) {
            if (use.getUser() instanceof GepInst gep) {
                discardDeadGeps(gep);
                if (gep.getUses().isEmpty()) {
                    gep.removeFromBlock();
                }
            }
        }
    }

    private static IrValue pointerOf(IrInstruction access) {
        return access instanceof LoadInst load ? load.getPointer()
                : ((StoreInst) access).getAddr();
    }

    /** load 的指针是第 0 个操作数，store 的地址是第 1 个。 */
    private static int pointerIndexOf(IrInstruction access) {
        return access instanceof LoadInst ? 0 : 1;
    }

    private static IrType scalarTypeOf(IrType type) {
        IrType current = type;
        while (current instanceof IrArrayType array) {
            current = array.getElementType();
        }
        return current;
    }

    private static Integer literalOf(IrValue value) {
        return value instanceof IrIntValue constant ? constant.getValue() : null;
    }
}