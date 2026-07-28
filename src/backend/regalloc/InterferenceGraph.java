package backend.regalloc;

import backend.riscv.PhysReg;
import backend.riscv.Reg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 单个寄存器堆的干涉图。
 * 邻接表只为虚拟寄存器维护，避免为预着色节点存一份巨大的列表。
 */
public final class InterferenceGraph {

    private final Map<Reg, Integer> ids = new HashMap<>();
    private final Set<Long> adjSet = new HashSet<>();
    private final Map<Reg, Set<Reg>> adjList = new HashMap<>();
    private final Map<Reg, Integer> degree = new HashMap<>();
    private final Map<Reg, Set<Reg>> moveRelated = new HashMap<>();
    private final List<Move> moves = new ArrayList<>();
    private final Set<Reg> virtualNodes = new LinkedHashSet<>();

    public record Move(Reg a, Reg b) {
    }

    public void addNode(Reg reg) {
        ids.computeIfAbsent(reg, key -> ids.size());
        if (reg.isVirtual()) {
            adjList.computeIfAbsent(reg, key -> new LinkedHashSet<>());
            degree.putIfAbsent(reg, 0);
            virtualNodes.add(reg);
        }
    }

    public void addEdge(Reg a, Reg b) {
        if (a.equals(b)) {
            return;
        }
        addNode(a);
        addNode(b);
        if (!adjSet.add(key(a, b))) {
            return;
        }
        link(a, b);
        link(b, a);
    }

    private void link(Reg from, Reg to) {
        // 预着色节点不维护邻接表：它的度恒为无穷，也不需要枚举它的邻居。
        if (from.isVirtual()) {
            adjList.get(from).add(to);
            degree.merge(from, 1, Integer::sum);
        }
    }

    private long key(Reg a, Reg b) {
        long x = ids.get(a);
        long y = ids.get(b);
        return x < y ? (x << 32) | y : (y << 32) | x;
    }

    /** 登记一条 move 的两端互为着色偏好，并记为合并候选。 */
    public void addMoveHint(Reg a, Reg b) {
        moveRelated.computeIfAbsent(a, key -> new LinkedHashSet<>()).add(b);
        moveRelated.computeIfAbsent(b, key -> new LinkedHashSet<>()).add(a);
        moves.add(new Move(a, b));
    }

    /** 所有 reg-reg 传送候选（可能含重复，合并方按并查集自行去重）。 */
    public List<Move> moves() {
        return Collections.unmodifiableList(moves);
    }

    public Set<Reg> moveHints(Reg reg) {
        return moveRelated.getOrDefault(reg, Set.of());
    }

    /** 两点之间是否已有干涉边。未登记的节点一律视为不干涉。 */
    public boolean interferes(Reg a, Reg b) {
        if (!ids.containsKey(a) || !ids.containsKey(b)) {
            return false;
        }
        return adjSet.contains(key(a, b));
    }

    public void combine(Reg target, Reg victim) {
        addNode(target);
        for (Reg neighbor : List.copyOf(adjacent(victim))) {
            unlink(neighbor, victim);
            addEdge(target, neighbor);
        }
        adjList.remove(victim);
        degree.remove(victim);
        virtualNodes.remove(victim);

        Set<Reg> hints = moveRelated.remove(victim);
        if (hints != null) {
            for (Reg hint : hints) {
                Set<Reg> back = moveRelated.get(hint);
                if (back != null) {
                    back.remove(victim);
                }
                if (!hint.equals(target)) {
                    moveRelated.computeIfAbsent(target, key -> new LinkedHashSet<>()).add(hint);
                    moveRelated.computeIfAbsent(hint, key -> new LinkedHashSet<>()).add(target);
                }
            }
        }
    }

    private void unlink(Reg from, Reg to) {
        if (!from.isVirtual()) {
            return;
        }
        Set<Reg> list = adjList.get(from);
        if (list != null && list.remove(to)) {
            degree.merge(from, -1, Integer::sum);
        }
    }

    /** 所有待着色的虚拟寄存器节点。 */
    public Set<Reg> virtualNodes() {
        return Collections.unmodifiableSet(virtualNodes);
    }

    public Set<Reg> adjacent(Reg reg) {
        return adjList.getOrDefault(reg, Set.of());
    }

    public int degree(Reg reg) {
        return reg.isVirtual() ? degree.getOrDefault(reg, 0) : Integer.MAX_VALUE;
    }

    public boolean isPrecolored(Reg reg) {
        return reg instanceof PhysReg;
    }
}