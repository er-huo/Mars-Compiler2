package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.other.PhiInst;
import pass.analysis.DominanceAnalysis;
import pass.analysis.LoopInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LoopSimplify extends TransformPass {

    private static final int MAX_ROUNDS = 64;

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    public LoopSimplify(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            changed |= simplifyFunction(function);
        }
        return changed;
    }

    /**
     * 每修好一处就重算支配树与循环信息再继续——插块会改变前驱集合，
     * 复用旧信息是这类变换最典型的错误来源。规模很小，重算不值得省。
     */
    private boolean simplifyFunction(IrFunction function) {
        boolean changed = false;
        for (int round = 0; round < MAX_ROUNDS; round++) {
            DominanceAnalysis dominance = new DominanceAnalysis(module);
            dominance.analyse();
            List<LoopInfo.Loop> loops =
                    LoopInfo.compute(function, dominance.getInfo(function));
            if (loops == null) {
                return changed;             // 不可归约 / 不规则重叠，整个函数放弃
            }
            boolean progressed = false;
            for (LoopInfo.Loop loop : loops) {
                if (fixExits(function, loop)
                        || fixLatch(function, loop)
                        || fixPreheader(function, loop)) {
                    progressed = true;
                    break;
                }
            }
            if (!progressed) {
                return changed;
            }
            changed = true;
        }
        return changed;
    }

    /** 出口块的前驱若混有循环外的块，就为「循环内的那部分前驱」插一个专用出口块。 */
    private boolean fixExits(IrFunction function, LoopInfo.Loop loop) {
        Map<IrBlock, List<IrBlock>> exits = new LinkedHashMap<>();
        for (IrBlock block : loop.body()) {
            for (IrBlock successor : block.getSuccessors()) {
                if (!loop.body().contains(successor)) {
                    exits.computeIfAbsent(successor, k -> new ArrayList<>()).add(block);
                }
            }
        }
        for (Map.Entry<IrBlock, List<IrBlock>> entry : exits.entrySet()) {
            IrBlock exit = entry.getKey();
            List<IrBlock> inside = dedup(entry.getValue());
            if (inside.size() == exit.getPredecessors().size()) {
                continue;                   // 前驱全在循环内，已经是专用出口
            }
            if (interpose(function, exit, inside)) {
                return true;
            }
        }
        return false;
    }


    /** 多条回边合并成一条：在所有 latch 与 header 之间插一个块。 */
    private boolean fixLatch(IrFunction function, LoopInfo.Loop loop) {
        List<IrBlock> latches = dedup(loop.latches());
        return latches.size() > 1 && interpose(function, loop.header(), latches);
    }


    /** header 在循环外应当恰有一个前驱，且它无条件跳向 header。 */
    private boolean fixPreheader(IrFunction function, LoopInfo.Loop loop) {
        List<IrBlock> outside = new ArrayList<>();
        for (IrBlock predecessor : loop.header().getPredecessors()) {
            if (!loop.body().contains(predecessor)) {
                outside.add(predecessor);
            }
        }
        if (outside.isEmpty()) {
            // header 就是函数入口。新建入口块会把 alloca 挪出入口块，后端对此有假设——放弃。
            return false;
        }
        if (outside.size() == 1
                && outside.getFirst().getLast() instanceof JumpInst jump
                && jump.getTargetBlock() == loop.header()) {
            return false;                   // 已经合格
        }
        return interpose(function, loop.header(), outside);
    }

    /**
     * 在 {@code preds → target} 这组边中间插一个新块，使它们收束成一条边。
     *
     * <p>{@code target} 里每个 Phi 原本对这组前驱各有一个入口，改写后只剩「来自新块」
     * 这一个入口：若这些入口的值本来就相同，直接用那个值；否则在新块里造一个 Phi 把它们接住。
     *
     * @return 是否真的插入了（遇到无法安全处理的形状时返回 false，fail-closed）
     */
    private boolean interpose(IrFunction function, IrBlock target, List<IrBlock> preds) {
        if (preds.isEmpty()) {
            return false;
        }
        for (IrBlock pred : preds) {
            // 同一个前驱有两条边通向 target（br cond, X, X）：Phi 里会有两个同源入口，
            // 收束后无法区分。这种块本该被折叠掉，这里保守放弃。
            if (pred.getLast() instanceof BrInst branch
                    && branch.getTrueBlock() == branch.getFalseBlock()) {
                return false;
            }
        }

        IrBlock fresh = new IrBlock(NAMES.getBlockName());
        for (IrInstruction instr : target.getInstructions()) {
            if (!(instr instanceof PhiInst phi)) {
                break;                      // Phi 恒在块首
            }
            IrValue merged = mergeIncoming(phi, preds, fresh);
            for (IrBlock pred : preds) {
                phi.removeIncoming(pred);
            }
            phi.addIncoming(merged, fresh);
        }
        fresh.addInstr(new JumpInst(target));

        for (IrBlock pred : preds) {
            pred.getLast().replaceOperand(target, fresh);
        }

        ArrayList<IrBlock> blocks = function.getBlocks();
        blocks.add(blocks.indexOf(target), fresh);
        return true;
    }

    /** 这些前驱在 {@code phi} 上的入口值：全相同就直接返回它，否则造一个汇聚 Phi。 */
    private IrValue mergeIncoming(PhiInst phi, List<IrBlock> preds, IrBlock fresh) {
        IrValue first = phi.getIncomingValueFor(preds.getFirst());
        boolean uniform = true;
        for (IrBlock pred : preds) {
            if (phi.getIncomingValueFor(pred) != first) {
                uniform = false;
                break;
            }
        }
        if (uniform) {
            return first;
        }
        PhiInst merged = new PhiInst(phi.getType(), NAMES.getLocalName());
        for (IrBlock pred : preds) {
            merged.addIncoming(phi.getIncomingValueFor(pred), pred);
        }
        fresh.addInstr(merged);
        return merged;
    }

    private static List<IrBlock> dedup(List<IrBlock> blocks) {
        Set<IrBlock> unique = new LinkedHashSet<>(blocks);
        return new ArrayList<>(unique);
    }
}
