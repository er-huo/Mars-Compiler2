package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.FptosiInst;
import midend.llvm.instr.cal.SitofpInst;
import midend.llvm.instr.cal.ZextInst;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import pass.analysis.AliasAnalysis;
import pass.analysis.DominanceAnalysis;
import pass.analysis.DominanceInfo;
import pass.analysis.LoopInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class LoopInvariantCodeMotion extends TransformPass {

    /**
     * 每个循环最多外提多少条。
     *
     * <p><b>外提不是免费的</b>：被提出去的值活跃区从「循环内一小段」拉长成「整个循环」，
     * 直接推高寄存器压力。
     */
    private static final int MAX_HOISTS_PER_LOOP = 8;

    private final DominanceAnalysis dominanceAnalysis;

    public LoopInvariantCodeMotion(IrModule module, DominanceAnalysis dominanceAnalysis) {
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
            DominanceInfo dominance = dominanceAnalysis.getInfo(function);
            List<LoopInfo.Loop> loops = LoopInfo.compute(function, dominance);
            if (loops == null) {
                continue;
            }

            loops.sort(Comparator.comparingInt(LoopInfo.Loop::depth).reversed());
            for (LoopInfo.Loop loop : loops) {
                changed |= hoist(loop);
            }
        }
        return changed;
    }

    private boolean hoist(LoopInfo.Loop loop) {
        IrBlock preheader = loop.preheader();
        if (preheader == null) {
            return false;
        }
        AliasAnalysis alias = new AliasAnalysis();

        Set<IrInstruction> hoistable = new LinkedHashSet<>();
        boolean progressed = true;
        int guard = 0;
        while (progressed) {
            if (++guard > 1000) {
                throw new IllegalStateException("LICM did not converge in "
                        + loop.header().getName());
            }
            progressed = false;
            for (IrBlock block : loop.body()) {
                for (IrInstruction instr : block.getInstructions()) {
                    if (hoistable.size() >= MAX_HOISTS_PER_LOOP) {
                        break;
                    }
                    if (!hoistable.contains(instr)
                            && canHoist(instr, loop, hoistable, alias)) {
                        hoistable.add(instr);
                        progressed = true;
                    }
                }
            }
        }
        if (hoistable.isEmpty()) {
            return false;
        }

        IrInstruction terminator = preheader.getLast();
        preheader.removeInstr(terminator);
        for (IrInstruction instr : hoistable) {
            instr.getBlock().removeInstr(instr);
            preheader.addInstr(instr);
        }
        preheader.addInstr(terminator);
        return true;
    }

    private static boolean mayBeClobbered(IrValue pointer, LoopInfo.Loop loop,
                                          AliasAnalysis alias) {
        for (IrBlock block : loop.body()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof StoreInst store
                        && AliasAnalysis.mayAlias(pointer, store.getAddr())) {
                    return true;
                }
                if (instr instanceof CallInst && alias.mayBeModifiedByCall(pointer)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean canHoist(IrInstruction instr, LoopInfo.Loop loop,
                                    Set<IrInstruction> hoistable, AliasAnalysis alias) {
        if (!isHoistableKind(instr, loop, alias)) {
            return false;
        }
        for (int i = 0; i < instr.getOperandCount(); i++) {
            if (!isInvariant(instr.getOperand(i), loop, hoistable)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isInvariant(IrValue value, LoopInfo.Loop loop,
                                       Set<IrInstruction> hoistable) {
        if (!(value instanceof IrInstruction instr)) {
            return true;
        }
        if (instr.getBlock() == null || !loop.body().contains(instr.getBlock())) {
            return true;
        }
        return hoistable.contains(instr);
    }

    private static boolean isHoistableKind(IrInstruction instr, LoopInfo.Loop loop,
                                           AliasAnalysis alias) {
        if (instr instanceof BinaryOperator binary) {

            return switch (binary.getOpType()) {
                case SDIV, SREM, FDIV, FREM -> false;
                default -> true;
            };
        }
        if (instr instanceof CmpInst || instr instanceof GepInst
                || instr instanceof ZextInst || instr instanceof SitofpInst
                || instr instanceof FptosiInst) {
            return true;
        }
        if (instr instanceof LoadInst load) {
            IrValue pointer = load.getPointer();
            // 只提「指针本身就是标量 alloca 或全局」的 load：这类地址恒有效，
            // 循环 0 次执行时提前读也不会越界。数组元素不在此列。
            return (pointer instanceof AllocaInst || pointer instanceof IrGlobalValue)
                    && !mayBeClobbered(pointer, loop, alias);
        }
        return false;
    }
}