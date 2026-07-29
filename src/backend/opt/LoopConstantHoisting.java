package backend.opt;

import backend.riscv.Reg;
import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.frame.RiscvModule;
import backend.riscv.text.RiscvBranch;
import backend.riscv.text.RiscvCompareBranch;
import backend.riscv.text.RiscvText;
import backend.riscv.text.fake.Li;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LoopConstantHoisting {

    private static final int MAX_HOISTS_PER_LOOP = 4;

    private LoopConstantHoisting() {
    }

    public static void run(RiscvModule module) {
        for (RiscvFunction function : module.getFunctions()) {
            hoist(function);
        }
    }

    private static void hoist(RiscvFunction function) {
        Map<Reg, Integer> defCounts = countDefs(function);
        Set<Reg> usedOutsideBranch = usedOutsideBranch(function);
        for (MachineLoops.Loop loop : MachineLoops.compute(function)) {
            RiscvBlock preheader = loop.preheader();
            if (preheader == null || loop.body().contains(preheader)) {
                continue;                                   // 形状不合格，fail-closed
            }
            hoistInto(function, loop, preheader, defCounts, usedOutsideBranch);
        }
    }

    private static void hoistInto(RiscvFunction function, MachineLoops.Loop loop,
                                  RiscvBlock preheader, Map<Reg, Integer> defCounts,
                                  Set<Reg> usedOutsideBranch) {
        Map<Integer, Reg> available = new HashMap<>();

        int budget = MAX_HOISTS_PER_LOOP;
        for (RiscvBlock block : loop.body()) {
            if (budget == 0) {
                return;
            }
            List<RiscvText> kept = new ArrayList<>(block.getInstructions().size());
            for (RiscvText instruction : block.getInstructions()) {
                if (budget > 0 && instruction instanceof Li li && li.getRd().isVirtual()
                        && defCounts.getOrDefault(li.getRd(), 0) == 1
                        && worthHoisting(li, usedOutsideBranch)) {
                    Reg existing = available.get(li.getValue());
                    if (existing != null) {
                        // preheader 里已有同值常量：整条删掉，把使用点改指过去。
                        replaceUses(function, li.getRd(), existing);
                    } else {
                        preheader.addBeforeTerminator(li);
                        available.put(li.getValue(), li.getRd());
                    }
                    budget--;
                    continue;
                }
                kept.add(instruction);
            }
            block.replaceInstructions(kept);
        }
    }

    /**
     * 什么样的 {@code li} 值得外提。两种，判据都是「这条指令<b>非存在不可</b>」：
     *
     * <ul>
     *   <li><b>使用点全是条件分支</b>：RV64 的 {@code blt}/{@code bge} 是 B 型，
     *       没有立即数形式，比较的右操作数只能先装进寄存器；</li>
     *   <li><b>立即数装不进 imm12</b>：小立即数的使用者多半能把它折成 {@code addi} 之类的
     *       立即数操作数，外提只是白白拉长一条活跃区；大立即数则必须实打实地物化
     *       一次，把它搬到循环外就是每轮净省一条指令。典型来源是 LSR 的大步长
     *       （{@code A[k][j]} 每轮跨一整行 = 4096 字节）。</li>
     * </ul>
     */
    private static boolean worthHoisting(Li li, Set<Reg> usedOutsideBranch) {
        return !usedOutsideBranch.contains(li.getRd()) || !fitsImm12(li.getValue());
    }

    private static boolean fitsImm12(int value) {
        return value >= -2048 && value <= 2047;
    }

    private static void replaceUses(RiscvFunction function, Reg from, Reg to) {
        for (RiscvBlock block : function.getBlocks()) {
            for (RiscvText instruction : block.getInstructions()) {
                instruction.replaceReg(from, to);
            }
        }
    }

    private static Map<Reg, Integer> countDefs(RiscvFunction function) {
        Map<Reg, Integer> counts = new HashMap<>();
        for (RiscvBlock block : function.getBlocks()) {
            for (RiscvText instruction : block.getInstructions()) {
                for (Reg def : instruction.defs()) {
                    counts.merge(def, 1, Integer::sum);
                }
            }
        }
        return counts;
    }

    private static Set<Reg> usedOutsideBranch(RiscvFunction function) {
        Set<Reg> used = new HashSet<>();
        for (RiscvBlock block : function.getBlocks()) {
            for (RiscvText instruction : block.getInstructions()) {
                if (instruction instanceof RiscvCompareBranch || instruction instanceof RiscvBranch) {
                    continue;
                }
                used.addAll(instruction.uses());
            }
        }
        return used;
    }
}