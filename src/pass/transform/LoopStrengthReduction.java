package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.Use;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.other.PhiInst;
import pass.analysis.DominanceAnalysis;
import pass.analysis.LoopInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.List;

/**
 * 循环地址强度削减：把 {@code &a[i]} 每轮重算的 {@code base + i*stride}
 * 换成一个每轮 {@code +stride} 的指针归纳变量。
 */
public class LoopStrengthReduction extends TransformPass {

    /**
     * 每个循环最多削减多少条地址。
     *
     * <p>每削减一条就多一个活跃穿越整个循环的指针 Phi——与 LICM 的外提预算是同一类
     * 寄存器压力权衡。4 条足够覆盖「一个循环里访问三四个数组」的常见形态。
     */
    private static final int MAX_SITES_PER_LOOP = 4;

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    private final DominanceAnalysis dominanceAnalysis;

    public LoopStrengthReduction(IrModule module, DominanceAnalysis dominanceAnalysis) {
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
            List<LoopInfo.Loop> loops =
                    LoopInfo.compute(function, dominanceAnalysis.getInfo(function));
            if (loops == null) {
                continue;
            }
            for (LoopInfo.Loop loop : loops) {
                changed |= reduce(loop);
            }
        }
        return changed;
    }

    private boolean reduce(LoopInfo.Loop loop) {
        IrBlock preheader = loop.preheader();
        if (preheader == null || loop.latches().size() != 1) {
            return false;
        }
        IrBlock latch = loop.latches().getFirst();
        PhiInst induction = findInduction(loop, preheader, latch);
        if (induction == null || !hasNoWrapExit(loop, induction)) {
            return false;
        }
        IrValue initial = induction.getIncomingValueFor(preheader);

        List<GepInst> sites = collectSites(loop, induction);
        if (sites.isEmpty()) {
            return false;
        }
        for (GepInst gep : sites) {
            rewrite(gep, loop, preheader, latch, initial);
        }
        return true;
    }

    /** header 里形如 {@code i = phi [i0, preheader], [i+1, latch]} 的整型 Phi。 */
    private static PhiInst findInduction(LoopInfo.Loop loop, IrBlock preheader, IrBlock latch) {
        for (IrInstruction instr : loop.header().getInstructions()) {
            if (!(instr instanceof PhiInst phi)) {
                break;          // Phi 恒在块首
            }
            if (phi.getIncomingCount() != 2 || !phi.getType().isInt()) {
                continue;
            }
            IrValue fromLatch = phi.getIncomingValueFor(latch);
            if (phi.getIncomingValueFor(preheader) == null
                    || !(fromLatch instanceof BinaryOperator update)
                    || update.getOpType() != BinaryOperator.OpType.ADD) {
                continue;
            }
            // 严格「+1」：非单位步长无法保证 §类注释 的 no-wrap 论证。
            if (isOne(update.getRhs()) && update.getLhs() == phi) {
                return phi;
            }
            if (isOne(update.getLhs()) && update.getRhs() == phi) {
                return phi;
            }
        }
        return null;
    }

    private static boolean isOne(IrValue value) {
        return value instanceof IrIntValue intValue && intValue.getValue() == 1;
    }

    /**
     * 出口条件必须是 {@code icmp slt i, bound}（bound 循环不变）且真边留在循环内。
     * 这样进入循环体就有 {@code i <= INT_MAX-1}，{@code i+1} 不回绕。
     */
    private static boolean hasNoWrapExit(LoopInfo.Loop loop, PhiInst induction) {
        if (!(loop.header().getLast() instanceof BrInst branch)
                || !(branch.getCond() instanceof CmpInst compare)
                || compare.getCmpType() != CmpInst.CmpType.ICMP
                || compare.getOpType() != CmpInst.OpType.SLT
                || compare.getLhs() != induction) {
            return false;
        }
        if (!loop.body().contains(branch.getTrueBlock())
                || loop.body().contains(branch.getFalseBlock())) {
            return false;       // 真边必须留在循环内、假边必须离开
        }
        return isInvariant(compare.getRhs(), loop);
    }

    private static boolean isInvariant(IrValue value, LoopInfo.Loop loop) {
        return !(value instanceof IrInstruction instr)
                || instr.getBlock() == null
                || !loop.body().contains(instr.getBlock());
    }

    /** {@code gep base, [i]}：base 循环不变、索引恰是归纳变量、结果只在循环内被使用。 */
    private static List<GepInst> collectSites(LoopInfo.Loop loop, PhiInst induction) {
        List<GepInst> sites = new ArrayList<>();
        for (IrBlock block : loop.body()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (sites.size() >= MAX_SITES_PER_LOOP) {
                    return sites;
                }
                if (instr instanceof GepInst gep
                        && gep.getIndex().size() == 1
                        && gep.getIndex().getFirst() == induction
                        && isInvariant(gep.getPointer(), loop)
                        && usedOnlyInside(gep, loop)) {
                    sites.add(gep);
                }
            }
        }
        return sites;
    }

    private static boolean usedOnlyInside(GepInst gep, LoopInfo.Loop loop) {
        for (Use use : gep.getUses()) {
            if (!(use.getUser() instanceof IrInstruction user)
                    || user.getBlock() == null
                    || !loop.body().contains(user.getBlock())) {
                return false;
            }
        }
        return true;
    }

    private static void rewrite(GepInst gep, LoopInfo.Loop loop,
                                IrBlock preheader, IrBlock latch, IrValue initial) {
        // preheader: p0 = gep base, [i0]
        ArrayList<IrValue> initialIndex = new ArrayList<>(1);
        initialIndex.add(initial);
        GepInst start = new GepInst(NAMES.getLocalName(), gep.getPointer(),
                initialIndex, gep.hasLeadingZero());
        preheader.insertBefore(preheader.getLast(), start);

        PhiInst pointer = new PhiInst(gep.getType(), NAMES.getLocalName());
        loop.header().linkAtHead(pointer);

        // latch: pnext = gep p, [1]
        // hasLeadingZero 必须是 false —— 那才是「指针前进一个 pointee」的语义，
        // 步长恰等于原 GEP 关于归纳变量的字节步长。
        ArrayList<IrValue> stepIndex = new ArrayList<>(1);
        stepIndex.add(new IrIntValue(1));
        GepInst step = new GepInst(NAMES.getLocalName(), pointer, stepIndex, false);
        latch.insertBefore(latch.getLast(), step);

        pointer.addIncoming(start, preheader);
        pointer.addIncoming(step, latch);

        gep.replaceAllUsesWith(pointer);
        gep.removeFromBlock();
    }
}