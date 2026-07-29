package pass.transform;

import midend.llvm.Use;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.FptosiInst;
import midend.llvm.instr.cal.SitofpInst;
import midend.llvm.instr.cal.ZextInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.other.PhiInst;
import pass.analysis.DominanceAnalysis;
import pass.analysis.DominanceInfo;
import pass.analysis.LoopInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CodeSinking extends TransformPass {

    private final DominanceAnalysis dominanceAnalysis;

    public CodeSinking(IrModule module, DominanceAnalysis dominanceAnalysis) {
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
            changed |= sinkFunction(function, dominanceAnalysis.getInfo(function));
        }
        return changed;
    }

    private boolean sinkFunction(IrFunction function, DominanceInfo dominance) {
        List<LoopInfo.Loop> loops = LoopInfo.compute(function, dominance);
        if (loops == null) {
            return false;                   // 循环深度不可知 ⇒ 那道闸无从判断，整函数放弃
        }
        Map<IrBlock, Integer> depth = new HashMap<>();
        for (LoopInfo.Loop loop : loops) {
            for (IrBlock block : loop.body()) {
                depth.merge(block, 1, Integer::sum);
            }
        }

        boolean changed = false;
        // 逆序遍历块与指令：先沉后面的，前面的依赖才可能跟着一起沉下去。
        List<IrBlock> blocks = new ArrayList<>(function.getBlocks());
        for (int b = blocks.size() - 1; b >= 0; b--) {
            IrBlock block = blocks.get(b);
            List<IrInstruction> instructions = block.getInstructions();
            for (int i = instructions.size() - 1; i >= 0; i--) {
                IrInstruction instr = instructions.get(i);
                if (!isSinkable(instr)) {
                    continue;
                }
                IrBlock target = commonUseBlock(instr, dominance);
                if (target == null || target == block
                        || depth.getOrDefault(target, 0) > depth.getOrDefault(block, 0)) {
                    continue;
                }
                block.removeInstr(instr);
                target.insertBefore(insertionPoint(target, instr), instr);
                instr.setBlock(target);
                changed = true;
            }
        }
        return changed;
    }

    /** 全部使用点所在块在支配树上的最近公共祖先；没有使用者时返回 null（交给 DCE）。 */
    private static IrBlock commonUseBlock(IrInstruction instr, DominanceInfo dominance) {
        IrBlock lca = null;
        for (Use use : instr.getUses()) {
            if (!(use.getUser() instanceof IrInstruction user) || user.getBlock() == null) {
                return null;
            }
            IrBlock at = user instanceof PhiInst phi ? incomingBlock(phi, instr) : user.getBlock();
            if (at == null) {
                return null;
            }
            lca = lca == null ? at : nearestCommonDominator(lca, at, dominance);
            if (lca == null) {
                return null;
            }
        }
        return lca;
    }

    /** Phi 的操作数「发生」在对应入边的前驱块；同一个值出现在多条入边时不下沉。 */
    private static IrBlock incomingBlock(PhiInst phi, IrInstruction value) {
        IrBlock found = null;
        for (int i = 0; i < phi.getIncomingCount(); i++) {
            if (phi.getIncomingValue(i) == value) {
                if (found != null) {
                    return null;
                }
                found = phi.getIncomingBlock(i);
            }
        }
        return found;
    }

    private static IrBlock nearestCommonDominator(IrBlock a, IrBlock b, DominanceInfo dominance) {
        for (IrBlock up = a; up != null; up = parentOf(up, dominance)) {
            if (dominance.dominates(up, b)) {
                return up;
            }
        }
        return null;
    }

    private static IrBlock parentOf(IrBlock block, DominanceInfo dominance) {
        IrBlock idom = dominance.getIdom(block);
        return idom == block ? null : idom;
    }

    /** 插在目标块里第一条用到它的指令之前；若那里没人直接用，就插在终结指令之前。 */
    private static IrInstruction insertionPoint(IrBlock target, IrInstruction instr) {
        for (IrInstruction candidate : target.getInstructions()) {
            if (candidate instanceof PhiInst) {
                continue;                   // Phi 恒在块首，不能插到它前面
            }
            for (int i = 0; i < candidate.getOperandCount(); i++) {
                if (candidate.getOperand(i) == instr) {
                    return candidate;
                }
            }
        }
        return target.getLast();
    }

    private static boolean isSinkable(IrInstruction instr) {
        return instr instanceof BinaryOperator || instr instanceof CmpInst
                || instr instanceof GepInst || instr instanceof ZextInst
                || instr instanceof SitofpInst || instr instanceof FptosiInst;
    }
}