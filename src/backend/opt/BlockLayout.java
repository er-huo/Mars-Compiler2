package backend.opt;

import backend.regalloc.LoopDepth;
import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.frame.RiscvModule;
import backend.riscv.text.RiscvBranch;
import backend.riscv.text.RiscvCompareBranch;
import backend.riscv.text.RiscvJump;
import backend.riscv.text.RiscvText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BlockLayout {

    private BlockLayout() {
    }

    public static void run(RiscvModule module) {
        for (RiscvFunction function : module.getFunctions()) {
            if (function.getBlocks().isEmpty() || !isReorderable(function)) {
                continue;
            }
            List<RiscvBlock> order = layout(function);
            List<RiscvBlock> blocks = function.getBlocks();
            blocks.clear();
            blocks.addAll(order);
            simplifyTerminators(order);
        }
    }

    private static boolean isReorderable(RiscvFunction function) {
        for (RiscvBlock block : function.getBlocks()) {
            RiscvText last = trailingJump(block);
            if (last == null || !last.isTerminator() || targetOf(last) != null) {
                return false;
            }
        }
        return true;
    }

    private static List<RiscvBlock> layout(RiscvFunction function) {
        LoopDepth.compute(function);
        Map<String, RiscvBlock> byLabel = new HashMap<>();
        for (RiscvBlock block : function.getBlocks()) {
            byLabel.put(block.getLabel(), block);
        }

        List<RiscvBlock> order = new ArrayList<>(function.getBlocks().size());
        Set<RiscvBlock> placed = new HashSet<>();
        for (RiscvBlock seed : function.getBlocks()) {
            RiscvBlock current = seed;
            while (current != null && placed.add(current)) {
                order.add(current);
                RiscvBlock next = preferredSuccessor(current, byLabel);
                current = next != null && !placed.contains(next) ? next : null;
            }
        }
        return order;
    }

    private static RiscvBlock preferredSuccessor(RiscvBlock block,
                                                 Map<String, RiscvBlock> byLabel) {
        if (!(trailingJump(block) instanceof RiscvJump jump)) {
            return null;
        }
        RiscvBlock fallback = byLabel.get(jump.getLabel());
        List<RiscvText> instructions = block.getInstructions();
        if (instructions.size() < 2) {
            return fallback;
        }
        String conditional = targetOf(instructions.get(instructions.size() - 2));
        RiscvBlock taken = conditional == null ? null : byLabel.get(conditional);
        if (taken != null && fallback != null
                && taken.getLoopDepth() > fallback.getLoopDepth()) {
            return taken;
        }
        return fallback;
    }

    private static void simplifyTerminators(List<RiscvBlock> order) {
        for (int i = 0; i < order.size() - 1; i++) {
            RiscvBlock block = order.get(i);
            String next = order.get(i + 1).getLabel();
            List<RiscvText> instructions = block.getInstructions();
            if (!(trailingJump(block) instanceof RiscvJump jump)) {
                continue;
            }
            if (jump.getLabel().equals(next)) {
                instructions.remove(instructions.size() - 1);           // 落空，整条删掉
                continue;
            }
            // 「条件分支 → T」+「j F」，而下一个块正是 T：反转条件直跳 F，落空到 T。
            if (instructions.size() >= 2
                    && targetOf(instructions.get(instructions.size() - 2)) != null
                    && targetOf(instructions.get(instructions.size() - 2)).equals(next)) {
                RiscvText inverted = invert(instructions.get(instructions.size() - 2),
                        jump.getLabel());
                if (inverted != null) {
                    instructions.remove(instructions.size() - 1);
                    instructions.set(instructions.size() - 1, inverted);
                }
            }
        }
    }

    private static RiscvText trailingJump(RiscvBlock block) {
        List<RiscvText> instructions = block.getInstructions();
        return instructions.isEmpty() ? null : instructions.get(instructions.size() - 1);
    }

    private static String targetOf(RiscvText instruction) {
        if (instruction instanceof RiscvBranch branch) {
            return branch.getLabel();
        }
        if (instruction instanceof RiscvCompareBranch branch) {
            return branch.getLabel();
        }
        return null;
    }

    /** 条件的精确对偶。注意 {@code blt a,b} 的反面是 {@code bge a,b}——<b>不交换操作数</b>。 */
    private static RiscvText invert(RiscvText instruction, String label) {
        if (instruction instanceof RiscvBranch branch) {
            RiscvBranch.BranchType type = branch.getType() == RiscvBranch.BranchType.BEQZ
                    ? RiscvBranch.BranchType.BNEZ : RiscvBranch.BranchType.BEQZ;
            return new RiscvBranch(type, branch.getRs(), label);
        }
        if (instruction instanceof RiscvCompareBranch branch) {
            RiscvCompareBranch.BranchType type = switch (branch.getType()) {
                case BEQ -> RiscvCompareBranch.BranchType.BNE;
                case BNE -> RiscvCompareBranch.BranchType.BEQ;
                case BLT -> RiscvCompareBranch.BranchType.BGE;
                case BGE -> RiscvCompareBranch.BranchType.BLT;
            };
            return new RiscvCompareBranch(type, branch.getRs1(), branch.getRs2(), label);
        }
        return null;
    }
}