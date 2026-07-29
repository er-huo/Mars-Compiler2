package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import pass.analysis.PurityAnalysis;
import pass.tpass.TransformPass;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DeadCodeElimination extends TransformPass {

    private PurityAnalysis purity;
    public DeadCodeElimination(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        purity = new PurityAnalysis(module);
        for (IrFunction function: module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            changed |= eliminate(function);
        }
        return changed;
    }

    private boolean eliminate(IrFunction function) {
        Set<IrInstruction> live = new HashSet<>();
        Deque<IrInstruction> worklist = new ArrayDeque<>();

        for (IrBlock block: function.getBlocks()) {
            for (IrInstruction instr: block.getInstructions()) {
                if (isRoot(instr) && live.add(instr)) {
                    worklist.addLast(instr);
                }
            }
        }

        while (!worklist.isEmpty()) {
            IrInstruction instr = worklist.removeFirst();
            for (int i = 0; i < instr.getOperandCount(); i++) {
                IrValue operand = instr.getOperand(i);
                if (operand instanceof IrInstruction def && live.add(def)) {
                    worklist.addLast(def);
                }
            }
        }

        List<IrInstruction> dead = new ArrayList<>();
        for (IrBlock block: function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (!live.contains(instr)) {
                    dead.add(instr);
                }
            }
        }
        for (IrInstruction instr: dead) {
            instr.removeFromBlock();
        }
        return !dead.isEmpty();
    }

    private boolean isRoot(IrInstruction instr) {
        if (instr instanceof CallInst call) {
            return !purity.isPure(call.getFunction());
        }
        return instr instanceof StoreInst
                || instr instanceof BrInst
                || instr instanceof JumpInst
                || instr instanceof RetInst;
    }
}