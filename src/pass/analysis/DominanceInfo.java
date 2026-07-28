package pass.analysis;

import midend.llvm.frame.IrBlock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DominanceInfo {
    // linkedHashSet 保证可复现
    private final Map<IrBlock, IrBlock> idom = new LinkedHashMap<>();
    private final Map<IrBlock, List<IrBlock>> children = new LinkedHashMap<>();
    private final Map<IrBlock, Set<IrBlock>> frontier = new LinkedHashMap<>();

    public void putIdom(IrBlock block, IrBlock dominator) {
        idom.put(block, dominator);
    }

    public void addChild(IrBlock parent, IrBlock child) {
        children.computeIfAbsent(parent, k -> new ArrayList<>()).add(child);
    }

    public void addFrontier(IrBlock block, IrBlock frontierBlock) {
        frontier.computeIfAbsent(block, k -> new LinkedHashSet<>()).add(frontierBlock);
    }

    public IrBlock getIdom(IrBlock block) {
        return idom.get(block);
    }

    public List<IrBlock> getChildren(IrBlock block) {
        List<IrBlock> list = children.get(block);
        return list == null ? Collections.emptyList() : Collections.unmodifiableList(list);
    }

    public Set<IrBlock> getFrontier(IrBlock block) {
        Set<IrBlock> set = frontier.get(block);
        return set == null ? Collections.emptySet() : Collections.unmodifiableSet(set);
    }

    /**
     * a 是否支配 b（含 a==b）：从 b 沿 idom 链上爬，遇到 a 即支配；
     * 爬到 entry（idom 指向自身）仍未遇到则不支配。
     */
    public boolean dominates(IrBlock a, IrBlock b) {
        IrBlock cur = b;
        while (cur != null) {
            if (cur == a) {
                return true;
            }
            IrBlock next = idom.get(cur);
            if (next == cur) {
                return false;
            }
            cur = next;
        }
        return false;
    }
}
