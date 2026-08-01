package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.Use;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrPointerType;

import java.util.ArrayList;
import java.util.List;
import pass.tpass.TransformPass;

/**
 * 全局标量局部化：只被 {@code main} 用到的标量全局，改成 {@code main} 入口的
 * {@code alloca}，交给 {@link Mem2Reg} 提升成 SSA 值。
 *
 * <p>SysY 程序里把计数器、规模、临时量声明成全局是很常见的写法
 * （实测 20 个性能用例里有 7 个这么写，`conv2d` 一个函数里就有 3 个，
 * 其中一个是**循环计数器**——每轮一读一写，全是访存）。
 * 只要它没跑出 {@code main}，那份"全局"的语义就是多余的。
 *
 * <h3>为什么限定 {@code main}</h3>
 * 全局的语义是**跨调用保持值**。把它换成局部变量，等于每次进函数都重置成初值——
 * 对被调用多次的函数这是错的。{@code main} 恰好只执行一次，所以这条语义无从体现。
 * 想放宽到别的函数，就得先证明它至多被调用一次，代价远大于收益。
 *
 * <h3>判据（fail-closed）</h3>
 * <ol>
 *   <li>标量（非数组）全局；
 *   <li><b>所有</b>使用都在 {@code main} 里；
 *   <li>每一处使用都是「以它为指针的 load」或「以它为地址的 store」——
 *       当过实参、被 GEP、被 store 进内存、以及一切没建模的用法，一律放弃。
 * </ol>
 *
 * <p>第 3 条同时兜住了"地址不逃逸"：能通过检查的用法都不会让地址流出去。
 */
public class GlobalLocalization extends TransformPass {

    public GlobalLocalization(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        IrFunction main = mainOf(module);
        if (main == null) {
            return false;
        }
        boolean changed = false;
        for (IrGlobalValue global : new ArrayList<>(module.getGlobalValues())) {
            if (localizable(global, main)) {
                localize(global, main);
                module.getGlobalValues().remove(global);
                changed = true;
            }
        }
        return changed;
    }

    private static IrFunction mainOf(IrModule module) {
        for (IrFunction function : module.getFunctions()) {
            if (!function.isLibrary() && "@main".equals(function.getName())
                    && !function.getBlocks().isEmpty()) {
                return function;
            }
        }
        return null;
    }

    private static boolean localizable(IrGlobalValue global, IrFunction main) {
        if (global.getValue() instanceof IrArrayValue) {
            return false;                       // 数组挪进栈会改变栈用量，不冒这个险
        }
        if (global.getUses().isEmpty()) {
            return false;
        }
        for (Use use : global.getUses()) {
            if (!(use.getUser() instanceof IrInstruction user)
                    || user.getBlock() == null
                    || !main.getBlocks().contains(user.getBlock())) {
                return false;                   // 有 main 之外的使用者
            }
            boolean modelled = (user instanceof LoadInst load && load.getPointer() == global)
                    || (user instanceof StoreInst store && store.getAddr() == global);
            if (!modelled) {
                return false;                   // GEP、实参、把地址存进内存……一律放弃
            }
        }
        return true;
    }

    private static void localize(IrGlobalValue global, IrFunction main) {
        IrBlock entry = main.getBlocks().getFirst();
        IrType type = ((IrPointerType) global.getType()).getReferenceType();
        AllocaInst local = new AllocaInst(type, NameAllocator.getInstance().getLocalName());
        entry.linkAtHead(local);

        // 全局是带初值的（没写就是零），局部变量没有，所以入口必须补一条初始化 store。
        // 它排在 alloca 之后、其余指令之前——因为 main 里可能先读后写。
        IrConstant initial = global.getValue();
        StoreInst initialize = new StoreInst(local, initial);
        entry.insertBefore(firstNonAlloca(entry), initialize);

        List<Use> uses = new ArrayList<>(global.getUses());
        for (Use use : uses) {
            IrInstruction user = (IrInstruction) use.getUser();
            user.setOperand(user instanceof LoadInst ? 0 : 1, local);
        }
    }

    /** 入口块里第一条非 alloca 的指令——初始化 store 要插在它前面。 */
    private static IrInstruction firstNonAlloca(IrBlock entry) {
        for (IrInstruction instr : entry.getInstructions()) {
            if (!(instr instanceof AllocaInst)) {
                return instr;
            }
        }
        return entry.getLast();
    }
}