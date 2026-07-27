package pass.transform;

import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.other.PhiInst;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class CfgNormalize extends TransformPass {
    public CfgNormalize(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary()) {
                continue;
            }
            changed |= truncateAfterTerminator(function);
            changed |= removeUnreachableBlocks(function);
            changed |= mergeStraightLineBlocks(function);
        }
        return changed;
    }

    /**
     * 合并直线块：若 A 的终结指令是无条件跳向 B，且 B 的唯一前驱就是 A，
     * 则把 B 的指令并入 A 并删除 B。
     *
     * <p>SCCP 折掉常量条件的分支后会留下大量「只含一条 {@code jump}」的空块链
     * （`b11: j b13` / `b13: j b14` …），这些跳转在目标机上是实打实的取指开销。
     *
     * <p>三个前提缺一不可：
     * <ul>
     *   <li>A 的终结指令是 {@code JumpInst}（唯一后继）；
     *   <li>B 只有 A 一个前驱——否则别的路径进入 B 时会漏掉 A 的代码；
     *   <li>B 内没有 Phi——单前驱的 Phi 本该被 {@code PhiSimplify} 消掉，
     *       这里保守跳过而不是自己去处理。
     * </ul>
     */
    private boolean mergeStraightLineBlocks(IrFunction function) {
        ArrayList<IrBlock> blocks = function.getBlocks();
        if (blocks.isEmpty()) {
            return false;
        }
        IrBlock entry = blocks.getFirst();
        boolean changed = false;
        boolean progressed = true;
        while (progressed) {
            progressed = false;
            for (IrBlock a : new ArrayList<>(blocks)) {
                if (!(a.getLast() instanceof JumpInst jump)) {
                    continue;
                }
                IrBlock b = jump.getTargetBlock();
                if (b == a || b == entry || b.getPredecessors().size() != 1
                        || b.getFirst() instanceof PhiInst) {
                    continue;
                }

                for (IrBlock successor : b.getSuccessors()) {
                    for (IrInstruction instr : successor.getInstructions()) {
                        if (instr instanceof PhiInst phi) {
                            phi.replaceOperand(b, a);
                        } else {
                            break;
                        }
                    }
                }
                jump.removeFromBlock();
                for (IrInstruction instr : b.getInstructions()) {
                    b.removeInstr(instr);
                    a.addInstr(instr);
                }
                blocks.remove(b);
                changed = true;
                progressed = true;
            }
        }
        return changed;
    }

    private boolean truncateAfterTerminator(IrFunction function) {
        boolean changed = false;
        for (IrBlock block : function.getBlocks()) {
            IrInstruction terminator = null;
            for (IrInstruction instr : block.getInstructions()) {
                if (isTerminator(instr)) {
                    terminator = instr;
                    break;
                }
            }
            if (terminator == null) {
                continue;
            }

            ArrayList<IrInstruction> dead = new ArrayList<>();
            for (IrInstruction cur = terminator.getNext(); cur != null; cur = cur.getNext()) {
                dead.add(cur);
            }
            for (IrInstruction instr : dead) {
                instr.removeFromBlock();
                changed = true;
            }
        }
        return changed;
    }

    private boolean removeUnreachableBlocks(IrFunction function) {
        ArrayList<IrBlock> blocks = function.getBlocks();
        if (blocks.isEmpty()) {
            return false;
        }
        IrBlock entry = blocks.getFirst();
        Set<IrBlock> reachable = new HashSet<>();
        ArrayList<IrBlock> worklist = new ArrayList<>();
        reachable.add(entry);
        worklist.add(entry);
        while (!worklist.isEmpty()) {
            IrBlock block = worklist.removeLast();
            for (IrBlock succ : block.getSuccessors()) {
                if (reachable.add(succ)) {
                    worklist.add(succ);
                }
            }
        }
        ArrayList<IrBlock> unreachable = new ArrayList<>();
        for (IrBlock block : blocks) {
            if (!reachable.contains(block)) {
                unreachable.add(block);
            }
        }
        if (unreachable.isEmpty()) {
            return false;
        }

        for (IrBlock block : unreachable) {
            for (IrInstruction instr : block.getInstructions()) {
                instr.removeFromBlock();
            }
        }
        blocks.removeAll(unreachable);
        return true;
    }

    private boolean isTerminator(IrInstruction instr) {
        return instr instanceof BrInst
                || instr instanceof JumpInst
                || instr instanceof RetInst;
    }
}
