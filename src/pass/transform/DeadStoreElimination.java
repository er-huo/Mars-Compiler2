package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import pass.analysis.AliasAnalysis;
import pass.tpass.TransformPass;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class DeadStoreElimination extends TransformPass {

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            AliasAnalysis alias = new AliasAnalysis();
            for (IrBlock block : function.getBlocks()) {
                changed |= eliminate(block, alias);
            }
        }
        return changed;
    }

    public DeadStoreElimination(IrModule module) {
        super(module);
    }

    private static boolean eliminate(IrBlock block, AliasAnalysis alias) {
        Set<IrValue> overwritten = new LinkedHashSet<>();
        List<IrInstruction> instructions = block.getInstructions();
        boolean changed = false;

        for (int i = instructions.size() - 1; i >= 0; i--) {
            IrInstruction instr = instructions.get(i);
            if (instr instanceof StoreInst store) {
                if (!overwritten.add(store.getAddr())) {
                    store.removeFromBlock();
                    changed = true;
                }
                continue;
            }
            if (instr instanceof LoadInst load) {
                overwritten.removeIf(address
                        -> AliasAnalysis.mayAlias(address, load.getPointer()));
                continue;
            }
            if (instr instanceof CallInst) {
                overwritten.removeIf(alias::mayBeModifiedByCall);
            }
        }
        return changed;
    }
}