package pass.transform;

import midend.llvm.NameAllocator;
import midend.llvm.Use;
import midend.llvm.User;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.other.PhiInst;
import pass.analysis.DominanceAnalysis;
import pass.analysis.DominanceInfo;
import pass.analysis.LoopInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class LoopClosedSsa extends TransformPass {

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    private final DominanceAnalysis dominanceAnalysis;

    public LoopClosedSsa(IrModule module, DominanceAnalysis dominanceAnalysis) {
        super(module);
        this.dominanceAnalysis = dominanceAnalysis;
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            DominanceInfo dominance = dominanceAnalysis.getInfo(function);
            List<LoopInfo.Loop> loops = LoopInfo.compute(function, dominance);
            if (loops == null) {
                continue;
            }
            // 由内向外：内层循环封闭之后，外层看到的「循环内定义」已经是内层的出口 Phi，
            // 层层收束，不会出现跨两层直接引用。
            loops.sort((a, b) -> Integer.compare(b.depth(), a.depth()));
            for (LoopInfo.Loop loop : loops) {
                changed |= close(loop, dominance);
            }
        }
        return changed;
    }

    private boolean close(LoopInfo.Loop loop, DominanceInfo dominance) {
        IrBlock exit = uniqueExit(loop);
        if (exit == null) {
            return false;
        }
        for (IrBlock predecessor : exit.getPredecessors()) {
            if (!loop.body().contains(predecessor)) {
                return false;       // 不是专用出口，LoopSimplify 本该修好
            }
        }

        boolean changed = false;
        for (IrBlock block : new ArrayList<>(loop.body())) {
            for (IrInstruction defined : block.getInstructions()) {
                if (defined.getType().isVoid()) {
                    continue;
                }
                changed |= closeValue(defined, loop, exit, dominance);
            }
        }
        return changed;
    }

    private static IrBlock uniqueExit(LoopInfo.Loop loop) {
        Set<IrBlock> exits = new LinkedHashSet<>();
        for (IrBlock block : loop.body()) {
            for (IrBlock successor : block.getSuccessors()) {
                if (!loop.body().contains(successor)) {
                    exits.add(successor);
                }
            }
        }
        return exits.size() == 1 ? exits.iterator().next() : null;
    }

    /** 把 {@code defined} 的全部循环外使用改接到出口块的一个新 Phi 上。 */
    private boolean closeValue(IrInstruction defined, LoopInfo.Loop loop,
                               IrBlock exit, DominanceInfo dominance) {
        List<int[]> outside = new ArrayList<>();        // {userIndexInList, operandIndex}
        List<User> users = new ArrayList<>();
        for (Use use : new ArrayList<>(defined.getUses())) {
            User user = use.getUser();
            if (!(user instanceof IrInstruction instr) || instr.getBlock() == null) {
                continue;
            }
            for (int i = 0; i < user.getOperandCount(); i++) {
                if (user.getOperand(i) != defined) {
                    continue;
                }
                IrBlock at = useSite(instr, i);
                if (at == null || loop.body().contains(at)) {
                    continue;
                }
                if (at == exit && instr instanceof PhiInst) {
                    continue;       // 出口块自己的 Phi 就是我们要建的那种，别自我封闭
                }
                if (!dominance.dominates(exit, at)) {
                    return false;   // 出口块管不到这个使用点，整条值放弃
                }
                users.add(instr);
                outside.add(new int[]{users.size() - 1, i});
            }
        }
        if (outside.isEmpty()) {
            return false;
        }

        PhiInst closed = new PhiInst(defined.getType(), NAMES.getLocalName());
        for (IrBlock predecessor : exit.getPredecessors()) {
            closed.addIncoming(defined, predecessor);
        }
        exit.linkAtHead(closed);

        for (int[] site : outside) {
            users.get(site[0]).setOperand(site[1], closed);
        }
        return true;
    }

    /** 这个操作数实际「发生」在哪个块：Phi 的操作数发生在对应的入边前驱里。 */
    private static IrBlock useSite(IrInstruction user, int operandIndex) {
        if (user instanceof PhiInst phi) {
            return phi.getIncomingBlock(operandIndex / 2);
        }
        return user.getBlock();
    }
}