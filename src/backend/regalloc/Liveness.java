package backend.regalloc;

import backend.riscv.Reg;
import backend.riscv.VirtReg;
import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.text.RiscvText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 单个寄存器堆内的活跃性分析：标准反向数据流迭代到不动点。
 *
 * <pre>
 *   liveOut(B) = ∪ liveIn(S),  S ∈ succ(B)
 *   liveIn(B)  = use(B) ∪ (liveOut(B) \ def(B))
 * </pre>
 *
 * <p>Phi 已在下降阶段消除，分析面对的是干净的 {@code mv}，不存在 phi 活跃性陷阱。
 */
public final class Liveness {

    private final RegClass regClass;
    private final Map<RiscvBlock, Set<Reg>> liveIn = new HashMap<>();
    private final Map<RiscvBlock, Set<Reg>> liveOut = new HashMap<>();

    private Liveness(RegClass regClass) {
        this.regClass = regClass;
    }

    public static Liveness compute(RiscvFunction function, RegClass regClass) {
        Liveness liveness = new Liveness(regClass);
        liveness.run(function);
        return liveness;
    }

    public Set<Reg> liveIn(RiscvBlock block) {
        return liveIn.get(block);
    }

    public Set<Reg> liveOut(RiscvBlock block) {
        return liveOut.get(block);
    }

    private void run(RiscvFunction function) {
        Map<RiscvBlock, Set<Reg>> upwardUse = new HashMap<>();
        Map<RiscvBlock, Set<Reg>> defined = new HashMap<>();

        for (RiscvBlock block : function.getBlocks()) {
            Set<Reg> uses = new HashSet<>();
            Set<Reg> defs = new HashSet<>();
            for (RiscvText instruction : block.getInstructions()) {
                for (Reg use : instruction.uses()) {
                    if (regClass.covers(use) && !defs.contains(use)) {
                        uses.add(use);
                    }
                }
                for (Reg def : instruction.defs()) {
                    if (regClass.covers(def)) {
                        defs.add(def);
                    }
                }
            }
            upwardUse.put(block, uses);
            defined.put(block, defs);
            liveIn.put(block, new HashSet<>(uses));
            liveOut.put(block, new HashSet<>());
        }

        List<RiscvBlock> reversed = new ArrayList<>(function.getBlocks());
        java.util.Collections.reverse(reversed);

        boolean changed = true;
        while (changed) {
            changed = false;
            for (RiscvBlock block : reversed) {
                Set<Reg> out = liveOut.get(block);
                for (RiscvBlock successor : block.getSuccessors()) {
                    changed |= out.addAll(liveIn.get(successor));
                }
                Set<Reg> in = liveIn.get(block);
                Set<Reg> blockDefs = defined.get(block);
                for (Reg reg : out) {
                    if (!blockDefs.contains(reg)) {
                        changed |= in.add(reg);
                    }
                }
            }
        }

        verifyEntry(function);
    }

    /**
     * 入口块的 liveIn 不得含虚拟寄存器——那意味着存在「用而未定」的值，
     * 是下降逻辑的 bug。这条断言极廉价，却能一次性抓住绝大多数 Translator 侧的错误。
     */
    private void verifyEntry(RiscvFunction function) {
        for (Reg reg : liveIn.get(function.getEntryBlock())) {
            if (reg instanceof VirtReg) {
                throw new IllegalStateException(
                        "virtual register " + reg + " is used before definition in "
                                + function.getName());
            }
        }
    }
}