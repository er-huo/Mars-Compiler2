package pass.analysis;

import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.other.PhiInst;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LoopInfo {

    private LoopInfo() {
    }

    public static final class Loop {
        private final IrBlock header;
        private final Set<IrBlock> body = new LinkedHashSet<>();
        private final List<IrBlock> latches = new ArrayList<>();
        private IrBlock preheader;
        private int depth;

        private Loop(IrBlock header) {
            this.header = header;
            this.body.add(header);
        }

        public IrBlock header() {
            return header;
        }

        public Set<IrBlock> body() {
            return body;
        }

        public List<IrBlock> latches() {
            return latches;
        }

        public IrBlock preheader() {
            return preheader;
        }

        public int depth() {
            return depth;
        }
    }

    public static List<Loop> compute(IrFunction function, DominanceInfo dominance) {
        Map<IrBlock, Loop> byHeader = new LinkedHashMap<>();
        for (IrBlock tail : function.getBlocks()) {
            for (IrBlock head : tail.getSuccessors()) {
                if (!dominance.dominates(head, tail)) {
                    continue;                       // 不是回边
                }
                Loop loop = byHeader.computeIfAbsent(head, Loop::new);
                loop.latches.add(tail);
                collectBody(loop, tail);
            }
        }

        List<Loop> loops = new ArrayList<>(byHeader.values());
        if (hasIrregularOverlap(loops)) {
            return null;
        }
        for (Loop loop : loops) {
            loop.depth = 0;
            for (Loop other : loops) {
                if (other != loop && other.body.containsAll(loop.body)) {
                    loop.depth++;
                }
            }
            loop.preheader = findPreheader(loop);
        }
        return loops;
    }

    public static PhiInst basicInduction(Loop loop) {
        if (loop.preheader == null || loop.latches.size() != 1) {
            return null;
        }
        IrBlock latch = loop.latches.getFirst();
        for (IrInstruction instr : loop.header.getInstructions()) {
            if (!(instr instanceof PhiInst phi)) {
                break;                          // Phi 恒在块首
            }
            if (phi.getIncomingCount() != 2 || !phi.getType().isInt()) {
                continue;
            }
            if (phi.getIncomingValueFor(loop.preheader) == null
                    || !(phi.getIncomingValueFor(latch) instanceof BinaryOperator update)
                    || update.getOpType() != BinaryOperator.OpType.ADD) {
                continue;
            }
            if ((isOne(update.getRhs()) && update.getLhs() == phi)
                    || (isOne(update.getLhs()) && update.getRhs() == phi)) {
                return phi;
            }
        }
        return null;
    }

    private static boolean isOne(IrValue value) {
        return value instanceof IrIntValue intValue && intValue.getValue() == 1;
    }

    private static void collectBody(Loop loop, IrBlock latch) {
        Deque<IrBlock> worklist = new ArrayDeque<>();
        if (loop.body.add(latch)) {
            worklist.push(latch);
        }
        while (!worklist.isEmpty()) {
            for (IrBlock predecessor : worklist.pop().getPredecessors()) {
                if (loop.body.add(predecessor)) {
                    worklist.push(predecessor);
                }
            }
        }
    }

    private static boolean hasIrregularOverlap(List<Loop> loops) {
        for (int i = 0; i < loops.size(); i++) {
            for (int j = i + 1; j < loops.size(); j++) {
                Set<IrBlock> a = loops.get(i).body;
                Set<IrBlock> b = loops.get(j).body;
                if (a.containsAll(b) || b.containsAll(a)) {
                    continue;
                }
                for (IrBlock block : a) {
                    if (b.contains(block)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static IrBlock findPreheader(Loop loop) {
        IrBlock found = null;
        for (IrBlock predecessor : loop.header.getPredecessors()) {
            if (loop.body.contains(predecessor)) {
                continue;
            }
            if (found != null) {
                return null;
            }
            found = predecessor;
        }
        if (found == null || !(found.getLast() instanceof JumpInst jump)
                || jump.getTargetBlock() != loop.header) {
            return null;
        }
        return found;
    }
}