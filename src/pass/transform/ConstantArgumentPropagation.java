package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.Use;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.other.CallInst;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConstantArgumentPropagation extends TransformPass {

    public ConstantArgumentPropagation(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        Map<IrFunction, List<CallInst>> callSites = collectCallSites();
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.isVarArg() || function.getBlocks().isEmpty()) {
                continue;
            }
            List<CallInst> calls = callSites.get(function);
            if (calls == null || calls.isEmpty()) {
                continue;
            }
            changed |= specialize(function, calls);
        }
        return changed;
    }

    private static boolean specialize(IrFunction function, List<CallInst> calls) {
        ArrayList<IrArgument> arguments = function.getArguments();
        boolean changed = false;
        for (int index = 0; index < arguments.size(); index++) {
            IrArgument argument = arguments.get(index);
            if (argument.getUses().isEmpty()) {
                continue;
            }
            IrConstant common = commonConstant(calls, index);
            if (common == null || common.getType() != argument.getType()) {
                continue;
            }
            argument.replaceAllUsesWith(common);
            changed = true;
        }
        return changed;
    }

    /** 全部调用点在该位置传的是否是同一个常量；否则 null。 */
    private static IrConstant commonConstant(List<CallInst> calls, int index) {
        IrConstant common = null;
        for (CallInst call : calls) {
            ArrayList<IrValue> arguments = call.getParas();
            if (index >= arguments.size()
                    || !(arguments.get(index) instanceof IrConstant constant)) {
                return null;
            }
            if (common == null) {
                common = constant;
            } else if (common != constant) {
                return null;                // 常量按值单例，对象不同即数值不同
            }
        }
        return common;
    }

    /**
     * 全模块扫一遍收集调用点。
     *
     * <p>不能走 {@code function.getUses()}——{@code CallInst} 只把实参登记成操作数，
     * 被调函数本身不是操作数，所以 use 链上看不到调用点。
     */
    private Map<IrFunction, List<CallInst>> collectCallSites() {
        Map<IrFunction, List<CallInst>> sites = new HashMap<>();
        for (IrFunction function : module.getFunctions()) {
            for (IrBlock block : function.getBlocks()) {
                for (IrInstruction instr : block.getInstructions()) {
                    if (instr instanceof CallInst call) {
                        sites.computeIfAbsent(call.getFunction(), key -> new ArrayList<>())
                                .add(call);
                    }
                }
            }
        }
        return sites;
    }
}