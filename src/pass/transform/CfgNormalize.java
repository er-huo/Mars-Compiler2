package pass.transform;

import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * CFG 规范化（仅 O1）：把每个函数的控制流图整理成可达、终结指令唯一的干净形态，
 * 为支配分析与 mem2reg 提供良定义的前置。
 */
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
