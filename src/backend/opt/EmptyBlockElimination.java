package backend.opt;

import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.frame.RiscvModule;
import backend.riscv.text.RiscvBranch;
import backend.riscv.text.RiscvCompareBranch;
import backend.riscv.text.RiscvJump;
import backend.riscv.text.RiscvText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EmptyBlockElimination {

    private EmptyBlockElimination() {
    }

    public static void run(RiscvModule module) {
        for (RiscvFunction function : module.getFunctions()) {
            eliminate(function);
        }
    }

    private static void eliminate(RiscvFunction function) {
        List<RiscvBlock> blocks = function.getBlocks();
        if (blocks.isEmpty()) {
            return;
        }
        RiscvBlock entry = blocks.getFirst();
        Set<RiscvBlock> removed = new HashSet<>();
        for (RiscvBlock block : new ArrayList<>(blocks)) {
            if (block == entry || removed.contains(block)) {
                continue;
            }
            String target = onlyJumpTarget(block);
            if (target == null || target.equals(block.getLabel())) {
                continue;
            }
            // 空块可能连成一串，顺着跳到最终落点，避免留下一条链。
            String destination = resolve(target, function, removed);
            if (destination.equals(block.getLabel())) {
                continue;                       // 绕回自己，说明是一圈空块，保留
            }
            for (RiscvBlock predecessor : function.getBlocks()) {
                retarget(predecessor, block.getLabel(), destination);
            }
            removed.add(block);
        }
        blocks.removeAll(removed);
    }

    /** 块里只有一条 {@code j L} 时返回 L，否则 null。 */
    private static String onlyJumpTarget(RiscvBlock block) {
        List<RiscvText> instructions = block.getInstructions();
        return instructions.size() == 1 && instructions.getFirst() instanceof RiscvJump jump
                ? jump.getLabel() : null;
    }

    /** 沿着「空块 → 空块」的链一路走到底。带步数上限，防止环形空块转不出来。 */
    private static String resolve(String label, RiscvFunction function, Set<RiscvBlock> removed) {
        String current = label;
        for (int step = 0; step < function.getBlocks().size(); step++) {
            RiscvBlock block = byLabel(function, current);
            if (block == null || removed.contains(block)) {
                return current;
            }
            String next = onlyJumpTarget(block);
            if (next == null || next.equals(current)) {
                return current;
            }
            current = next;
        }
        return current;
    }

    private static RiscvBlock byLabel(RiscvFunction function, String label) {
        for (RiscvBlock block : function.getBlocks()) {
            if (block.getLabel().equals(label)) {
                return block;
            }
        }
        return null;
    }

    private static void retarget(RiscvBlock block, String from, String to) {
        for (RiscvText instruction : block.getInstructions()) {
            if (instruction instanceof RiscvBranch branch && branch.getLabel().equals(from)) {
                branch.setLabel(to);
            } else if (instruction instanceof RiscvCompareBranch branch
                    && branch.getLabel().equals(from)) {
                branch.setLabel(to);
            } else if (instruction instanceof RiscvJump jump && jump.getLabel().equals(from)) {
                jump.setLabel(to);
            }
        }
    }
}