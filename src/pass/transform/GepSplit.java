package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.memory.GepInst;
import pass.tpass.TransformPass;

import java.util.ArrayList;

public class GepSplit extends TransformPass {

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    public GepSplit(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary()) {
                continue;
            }
            for (IrBlock block : function.getBlocks()) {
                for (IrInstruction instr : block.getInstructions()) {
                    if (instr instanceof GepInst gep && gep.getIndex().size() > 1) {
                        split(gep);
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private void split(GepInst gep) {
        ArrayList<IrValue> indices = gep.getIndex();
        IrValue pointer = gep.getPointer();
        boolean leadingZero = gep.hasLeadingZero();

        GepInst current = null;
        for (int i = 0; i < indices.size(); i++) {
            ArrayList<IrValue> single = new ArrayList<>(1);
            single.add(indices.get(i));
            current = new GepInst(NAMES.getLocalName(), pointer, single, leadingZero);
            gep.getBlock().insertBefore(gep, current);
            pointer = current;
            leadingZero = true;
        }

        gep.replaceAllUsesWith(current);
        gep.removeFromBlock();
    }
}