package backend.regalloc;

import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 在 CFG 上找回边、由自然循环嵌套算出每个块的循环深度，写入
 * {@link RiscvBlock#setLoopDepth(int)}。
 *
 * <p>循环深度只参与 {@code spillCost} 的权重，<b>算错只会让选择的溢出对象变差（更慢），
 * 不会产生错误汇编</b>。
 */
public final class LoopDepth {

    private LoopDepth() {
    }

    public static void compute(RiscvFunction function) {
        for (RiscvBlock block : function.getBlocks()) {
            block.setLoopDepth(0);
        }
        List<RiscvBlock> blocks = function.getBlocks();
        if (blocks.isEmpty()) {
            return;
        }

        // DFS 找回边：后继若是当前 DFS 路径上的祖先，则该边是回边。
        Map<RiscvBlock, Integer> state = new HashMap<>();   // 0=未访问 1=在栈上 2=已完成
        List<RiscvBlock[]> backEdges = new ArrayList<>();
        dfs(function.getEntryBlock(), state, backEdges);

        for (RiscvBlock[] edge : backEdges) {
            for (RiscvBlock block : naturalLoop(edge[0], edge[1])) {
                block.setLoopDepth(block.getLoopDepth() + 1);
            }
        }
    }

    private static void dfs(RiscvBlock start, Map<RiscvBlock, Integer> state,
                            List<RiscvBlock[]> backEdges) {
        Deque<RiscvBlock> path = new ArrayDeque<>();
        Deque<Integer> cursor = new ArrayDeque<>();
        path.push(start);
        cursor.push(0);
        state.put(start, 1);

        while (!path.isEmpty()) {
            RiscvBlock block = path.peek();
            int index = cursor.pop();
            if (index < block.getSuccessors().size()) {
                cursor.push(index + 1);
                RiscvBlock next = block.getSuccessors().get(index);
                int next_state = state.getOrDefault(next, 0);
                if (next_state == 1) {
                    backEdges.add(new RiscvBlock[]{block, next});
                } else if (next_state == 0) {
                    state.put(next, 1);
                    path.push(next);
                    cursor.push(0);
                }
            } else {
                state.put(block, 2);
                path.pop();
            }
        }
    }

    /** 自然循环：回边头 head + 所有能不经过 head 反向到达 tail 的块。 */
    private static Set<RiscvBlock> naturalLoop(RiscvBlock tail, RiscvBlock head) {
        Set<RiscvBlock> body = new HashSet<>();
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