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
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;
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

    private static final int MAX_STEP_ELEMENTS = 1 << 20;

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

        List<Chain> sites = collectSites(loop, induction);
        if (sites.isEmpty()) {
            return false;
        }
        for (Chain chain : sites) {
            rewrite(chain, loop, preheader, latch, initial);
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

    /**
     * 一条待削减的地址链：{@code geps.getFirst()} 的下标是归纳变量，其后每一条的下标都是
     * 循环不变量。{@code step} 是「归纳变量 +1 时，链末端指针前进多少个 pointee」。
     *
     * <p>没有尾巴时 {@code step == 1}，完全退化成最朴素的 {@code &a[i]} 形态。
     */
    private record Chain(List<GepInst> geps, int step) {
        GepInst head() {
            return geps.getFirst();
        }

        GepInst tail() {
            return geps.getLast();
        }
    }

    /**
     * {@code gep base, [i]}：base 循环不变、索引恰是归纳变量、结果只在循环内被使用。
     * 随后尽可能把「下标全是循环不变量」的后继 GEP 并进同一条链（见 {@link #extend}）。
     */
    private static List<Chain> collectSites(LoopInfo.Loop loop, PhiInst induction) {
        List<Chain> sites = new ArrayList<>();
        for (IrBlock block : loop.body()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (sites.size() >= MAX_SITES_PER_LOOP) {
                    return sites;
                }
                if (instr instanceof GepInst gep
                        && gep.getIndex().size() == 1
                        && gep.getIndex().getFirst() == induction
                        && isInvariant(gep.getPointer(), loop)) {
                    Chain chain = extend(gep, loop);
                    if (chain != null && usedOnlyInside(chain.tail(), loop)) {
                        sites.add(chain);
                    }
                }
            }
        }
        return sites;
    }

    /**
     * 把 {@code gep(gep(base,[i]), 0, j)}（{@code j} 循环不变）整条并成一个归纳变量。
     *
     * <p><b>为什么必须做</b>：{@code GepSplit} 把 {@code &m[i][j]} 拆成两级，
     * 只削减外层的话，内层那条「行首址 + j*4」就留在循环里每轮重算——
     * 64×64 矩阵乘法的最内层因此白付 {@code slli} + {@code add} 两条指令。
     *
     * <p><b>步长怎么算</b>：外层指针每 +1 前进一整个 pointee。每穿过一层
     * {@code [N x T]}（带前导 0 的下标），pointee 从 {@code [N x T]} 变成 {@code T}，
     * 于是以 {@code T} 为单位的步长要乘 N；不带前导 0 的下标只是同类型偏移，步长不变。
     * 全程只用到 {@code IrArrayType.getLen()}，<b>不需要字节大小</b>——
     * 中端因此不必依赖后端的 {@code TypeSize}。
     *
     * <p>只在「每一级恰好一个使用」时延长——否则中间结果还有别人在用、删不掉，
     * 白白多一个归纳变量。返回 null 表示这条链不可用。
     */
    private static Chain extend(GepInst head, LoopInfo.Loop loop) {
        List<GepInst> geps = new ArrayList<>();
        geps.add(head);
        long step = 1;
        GepInst current = head;
        while (current.getUses().size() == 1) {
            if (!(current.getUses().getFirst().getUser() instanceof GepInst next)
                    || next.getPointer() != current
                    || next.getBlock() == null
                    || !loop.body().contains(next.getBlock())
                    || next.getIndex().size() != 1
                    || !isInvariant(next.getIndex().getFirst(), loop)) {
                break;
            }
            if (next.hasLeadingZero()) {
                if (!(pointeeOf(current) instanceof IrArrayType array)) {
                    break;
                }
                step *= array.getLen();
                if (step <= 0 || step > MAX_STEP_ELEMENTS) {
                    return null;            // 溢出或大得离谱，fail-closed
                }
            }
            geps.add(next);
            current = next;
        }
        return new Chain(geps, (int) step);
    }

    private static IrType pointeeOf(GepInst gep) {
        return ((IrPointerType) gep.getType()).getReferenceType();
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

    private static void rewrite(Chain chain, LoopInfo.Loop loop,
                                IrBlock preheader, IrBlock latch, IrValue initial) {
        // preheader: 把整条链原样套在归纳变量的初值上，得到起始地址。
        // 链上每个不变下标都定义在循环外，而 preheader 是循环唯一的入口，
        // 故它们必然支配 preheader——可以放心引用。
        IrValue pointerBase = chain.head().getPointer();
        for (GepInst gep : chain.geps()) {
            ArrayList<IrValue> index = new ArrayList<>(1);
            index.add(gep == chain.head() ? initial : gep.getIndex().getFirst());
            GepInst cloned = new GepInst(NAMES.getLocalName(), pointerBase, index,
                    gep.hasLeadingZero());
            preheader.insertBefore(preheader.getLast(), cloned);
            pointerBase = cloned;
        }

        PhiInst pointer = new PhiInst(chain.tail().getType(), NAMES.getLocalName());
        loop.header().linkAtHead(pointer);

        // latch: pnext = gep p, [step]
        // hasLeadingZero 必须是 false —— 那才是「指针前进 step 个 pointee」的语义。
        ArrayList<IrValue> stepIndex = new ArrayList<>(1);
        stepIndex.add(new IrIntValue(chain.step()));
        GepInst step = new GepInst(NAMES.getLocalName(), pointer, stepIndex, false);
        latch.insertBefore(latch.getLast(), step);

        pointer.addIncoming(pointerBase, preheader);
        pointer.addIncoming(step, latch);

        chain.tail().replaceAllUsesWith(pointer);
        // 从末端往回删：每一级都只有下一级这一个使用者，删掉后自然变成死指令。
        for (int i = chain.geps().size() - 1; i >= 0; i--) {
            chain.geps().get(i).removeFromBlock();
        }
    }
}