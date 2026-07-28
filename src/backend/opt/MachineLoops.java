package backend.opt;

import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.text.RiscvText;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MachineLoops {

    public record Loop(RiscvBlock header, Set<RiscvBlock> body, RiscvBlock preheader) {
    }

    private MachineLoops() {
    }

    public static List<Loop> compute(RiscvFunction function) {
        List<Loop> loops = new ArrayList<>();
        if (function.getBlocks().isEmpty()) {
            return loops;
        }
        // 同一个 header 可能有多条回边（多个 continue 落点），循环体取并集。
        Map<RiscvBlock, Set<RiscvBlock>> bodies = new HashMap<>();
        for (RiscvBlock[] edge : backEdges(function)) {
            bodies.computeIfAbsent(edge[1], key -> new LinkedHashSet<>())
                    .addAll(naturalLoop(edge[0], edge[1]));
        }
        for (Map.Entry<RiscvBlock, Set<RiscvBlock>> entry : bodies.entrySet()) {
            RiscvBlock header = entry.getKey();
            loops.add(new Loop(header, entry.getValue(), preheaderOf(header, entry.getValue())));
        }
        return loops;
    }

    /**
     * preheader = 循环头在循环体外的**唯一**前驱，且必须以无条件跳转进入。
     *
     * <p>若它以条件分支结尾（临界边），在其末尾插指令会让另一条分支也执行；
     * 若有多个体外前驱，则没有一个点支配全部入口。两种情况都返回 null，调用方放弃该循环。
     */
    private static RiscvBlock preheaderOf(RiscvBlock header, Set<RiscvBlock> body) {
        RiscvBlock candidate = null;
        for (RiscvBlock pred : header.getPredecessors()) {
            if (body.contains(pred)) {
                continue;
            }
            if (candidate != null) {
                return null;
            }
            candidate = pred;
        }
        if (candidate == null || candidate.getSuccessors().size() != 1) {
            return null;
        }
        List<RiscvText> instructions = candidate.getInstructions();
        return instructions.isEmpty() || !instructions.getLast().isTerminator() ? null : candidate;
    }

    private static List<RiscvBlock[]> backEdges(RiscvFunction function) {
        Map<RiscvBlock, Integer> state = new HashMap<>();   // 0=未访问 1=在栈上 2=已完成
        List<RiscvBlock[]> backEdges = new ArrayList<>();
        Deque<RiscvBlock> path = new ArrayDeque<>();
        Deque<Integer> cursor = new ArrayDeque<>();

        RiscvBlock start = function.getEntryBlock();
        path.push(start);
        cursor.push(0);
        state.put(start, 1);

        while (!path.isEmpty()) {
            RiscvBlock block = path.peek();
            int index = cursor.pop();
            if (index < block.getSuccessors().size()) {
                cursor.push(index + 1);
                RiscvBlock next = block.getSuccessors().get(index);
                int nextState = state.getOrDefault(next, 0);
                if (nextState == 1) {
                    backEdges.add(new RiscvBlock[]{block, next});
                } else if (nextState == 0) {
                    state.put(next, 1);
                    path.push(next);
                    cursor.push(0);
                }
            } else {
                state.put(block, 2);
                path.pop();
            }
        }
        return backEdges;
    }

    /** 自然循环：head + 所有能不经过 head 反向到达 tail 的块。 */
    private static Set<RiscvBlock> naturalLoop(RiscvBlock tail, RiscvBlock head) {
        Set<RiscvBlock> body = new LinkedHashSet<>();
        body.add(head);
        Deque<RiscvBlock> worklist = new ArrayDeque<>();
        if (body.add(tail)) {
            worklist.push(tail);
        }
        while (!worklist.isEmpty()) {
            RiscvBlock block = worklist.pop();
            for (RiscvBlock pred : block.getPredecessors()) {
                if (body.add(pred)) {
                    worklist.push(pred);
                }
            }
        }
        return body;
    }
}