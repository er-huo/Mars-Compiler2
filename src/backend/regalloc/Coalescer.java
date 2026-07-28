package backend.regalloc;

import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.VirtReg;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 保守寄存器合并（Briggs / George）。
 *
 * <p>B1 的「move 不连边 + 偏好着色」只是<b>建议</b>：`mv d, s` 的两端能否拿到同色，
 * 取决于 select 到 d 时 s 是否已着色、且那个颜色是否恰好可用。合并则把二者
 * <b>强制</b>成一个节点，只要判据通过就必然同色，那条 mv 必然消失。
 *
 * <p>两条判据都是「合并后不会让原本可着色的图变得不可着色」的<b>充分</b>条件：
 * <ul>
 *   <li><b>Briggs</b>（两端都是虚拟寄存器）：合并节点的邻居中，度 ≥ K 的少于 K 个。
 *       度 &lt; K 的邻居迟早能被 simplify 摘掉，摘完后合并节点的度必 &lt; K。</li>
 *   <li><b>George</b>（一端预着色，无法枚举其邻居）：虚拟端 b 的每个邻居 t 满足
 *       「t 的度 &lt; K」或「t 已与 a 干涉」。前者迟早被摘掉，后者本就受 a 约束，
 *       合并没有引入任何新约束。</li>
 * </ul>
 */
final class Coalescer {

    private final InterferenceGraph graph;
    private final RegClass regClass;
    private final int colorCount;

    private final Map<Reg, Reg> alias = new HashMap<>();

    private int merged;

    Coalescer(InterferenceGraph graph, RegClass regClass, int colorCount) {
        this.graph = graph;
        this.regClass = regClass;
        this.colorCount = colorCount;
    }

    /** 已完成的合并次数（= 必然消失的 mv 条数）。 */
    int mergedCount() {
        return merged;
    }

    /** 把一个原始寄存器映射到它所属的合并代表。 */
    Reg resolve(Reg reg) {
        Reg current = reg;
        Reg next;
        while ((next = alias.get(current)) != null) {
            current = next;
        }
        return current;
    }

    void run() {
        List<InterferenceGraph.Move> pending = new ArrayList<>(graph.moves());
        boolean changed = true;
        while (changed) {
            changed = false;
            List<InterferenceGraph.Move> retained = new ArrayList<>(pending.size());
            for (InterferenceGraph.Move move : pending) {
                Reg a = resolve(move.a());
                Reg b = resolve(move.b());
                if (a.equals(b)) {
                    continue;                       // 已经是同一个节点，move 自然消失
                }
                // 统一把预着色端放到 a
                if (!b.isVirtual()) {
                    Reg swap = a;
                    a = b;
                    b = swap;
                }
                if (!b.isVirtual()                  // 两端都是物理寄存器：无从合并
                        || graph.interferes(a, b)   // 真干涉：合并会产生非法着色
                        || !eligible(a, b)) {
                    continue;                       // 永久放弃这条 move
                }
                if (!safe(a, b)) {
                    retained.add(move);             // 判据暂时不过，留待下一轮
                    continue;
                }
                graph.combine(a, b);
                alias.put(b, a);
                merged++;
                changed = true;
            }
            pending = retained;
        }
    }

    /** 结构性前置条件（与度数无关，不过就永久放弃）。 */
    private boolean eligible(Reg a, Reg b) {
        if (a instanceof PhysReg physical) {
            return regClass.pool().contains(physical);
        }
        return ((VirtReg) a).width() == ((VirtReg) b).width();
    }

    /** a 预着色走 George，否则走 Briggs。 */
    private boolean safe(Reg a, Reg b) {
        return a.isVirtual() ? briggs(a, b) : george(a, b);
    }

    private boolean briggs(Reg a, Reg b) {
        int significant = 0;
        for (Reg neighbor : graph.adjacent(a)) {
            if (graph.degree(neighbor) >= colorCount) {
                significant++;
            }
        }
        for (Reg neighbor : graph.adjacent(b)) {
            // 已在 a 的邻居里数过的不重复计数
            if (graph.degree(neighbor) >= colorCount && !graph.interferes(a, neighbor)) {
                significant++;
            }
        }
        return significant < colorCount;
    }

    private boolean george(Reg a, Reg b) {
        for (Reg neighbor : graph.adjacent(b)) {
            if (graph.degree(neighbor) < colorCount || graph.interferes(a, neighbor)) {
                continue;
            }
            return false;
        }
        return true;
    }
}
