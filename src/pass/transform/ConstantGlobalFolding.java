package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import pass.analysis.AliasAnalysis;
import pass.transform.algebra.Constants;
import pass.tpass.TransformPass;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Queue;

public class ConstantGlobalFolding extends TransformPass {

    public ConstantGlobalFolding(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        AliasAnalysis alias = new AliasAnalysis();
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary()) {
                continue;
            }
            for (IrBlock block : function.getBlocks()) {
                for (IrInstruction instr : new ArrayList<>(block.getInstructions())) {
                    if (!(instr instanceof LoadInst load)) {
                        continue;
                    }
                    IrConstant value = constantAt(load.getPointer(), alias);
                    if (value != null) {
                        load.replaceAllUsesWith(value);
                        load.removeFromBlock();
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    /** 这个地址上放的是不是一个编译期就知道的常量。 */
    private static IrConstant constantAt(IrValue pointer, AliasAnalysis alias) {
        if (!alias.isReadOnly(pointer)) {
            return null;
        }
        if (pointer instanceof IrGlobalValue scalar) {
            return scalar.getValue() instanceof IrArrayValue ? null : scalar.getValue();
        }
        if (!(pointer instanceof GepInst gep)
                || !(gep.getPointer() instanceof IrGlobalValue global)
                || !gep.hasLeadingZero()
                || !(global.getValue() instanceof IrArrayValue initializer)) {
            return null;
        }
        // 每一维的下标都得是常量，否则读的是哪个元素根本不知道
        Queue<Integer> indices = new ArrayDeque<>();
        for (IrValue index : gep.getIndex()) {
            Integer constant = Constants.intOf(index);
            if (constant == null || constant < 0) {
                return null;
            }
            indices.add(constant);
        }
        // 下标数必须刚好走到标量元素；少一维读到的是子数组，不是一个值
        return indices.isEmpty() || dimensions(initializer) != indices.size()
                ? null : initializer.getBasicValue(indices);
    }

    /** 初始值嵌套了几层数组。 */
    private static int dimensions(IrConstant value) {
        int depth = 0;
        IrConstant current = value;
        while (current instanceof IrArrayValue array) {
            depth++;
            current = array.getValues().isEmpty() ? null : array.getValues().getFirst();
        }
        return depth;
    }
}