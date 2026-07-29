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

    private static boolean worthHoisting(Li li, Set<Reg> usedOutsideBranch) {
        return !usedOutsideBranch.contains(li.getRd());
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