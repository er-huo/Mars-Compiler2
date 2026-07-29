package pass.analysis;

import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;

import java.util.HashSet;
import java.util.Set;

public final class PurityAnalysis {

    private final Set<IrFunction> pure = new HashSet<>();

    public PurityAnalysis(IrModule module) {
        for (IrFunction function : module.getFunctions()) {
            if (!function.isLibrary() && !function.getBlocks().isEmpty()) {
                pure.add(function);         // 乐观起点，随后逐轮排除
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (IrFunction function : new HashSet<>(pure)) {
                if (writesMemoryOrCallsImpure(function)) {
                    pure.remove(function);
                    changed = true;
                }
            }
        }
    }

    public boolean isPure(IrFunction function) {
        return pure.contains(function);
    }

    private boolean writesMemoryOrCallsImpure(IrFunction function) {
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof StoreInst) {
                    return true;
                }
                if (instr instanceof CallInst call && !pure.contains(call.getFunction())) {
                    return true;
                }
            }
        }
        return false;
    }
}