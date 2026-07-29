package backend.regalloc;

import backend.riscv.FrameObject;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.VirtReg;
import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.frame.RiscvModule;
import backend.riscv.text.RiscvText;
import backend.riscv.text.fake.La;
import backend.riscv.text.fake.Li;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chaitin–Briggs 迭代式图着色寄存器分配。
 */
public final class GraphColoringAllocator {

    private static final int MAX_ITERATIONS = 10;

    /** 可重算的值在挑溢出对象时的代价折扣：重算一条 li 比一次 ld 便宜得多，但不是免费。 */
    private static final int REMAT_DISCOUNT = 8;

    private final RiscvFunction function;
    private final RegClass regClass;
    private final int colorCount;

    /** 溢出重写产生的短命临时：永不再被选为溢出对象。 */
    private final Set<Reg> spillTemps = new HashSet<>();

    private GraphColoringAllocator(RiscvFunction function, RegClass regClass) {
        this.function = function;
        this.regClass = regClass;
        this.colorCount = regClass.size();
    }

    public static void run(RiscvModule module) {
        for (RiscvFunction function : module.getFunctions()) {
            LoopDepth.compute(function);
            new GraphColoringAllocator(function, RegClass.INT).allocate();
            new GraphColoringAllocator(function, RegClass.FLOAT).allocate();
        }
    }

    private void allocate() {
        boolean coalesce = true;
        for (int iteration = 1; ; iteration++) {
            if (iteration > MAX_ITERATIONS) {
                throw new IllegalStateException("register allocation did not converge in "
                        + function.getName() + " / " + regClass);
            }
            Liveness liveness = Liveness.compute(function, regClass);
            InterferenceGraph graph = build(liveness);
            Coalescer coalescer = new Coalescer(graph, regClass, colorCount);
            if (coalesce) {
                coalescer.run();
            }
            List<Reg> order = simplify(graph, spillCosts(coalescer));
            Map<Reg, PhysReg> colors = new HashMap<>();
            List<VirtReg> spilled = select(graph, coalescer, order, colors);
            if (spilled.isEmpty()) {
                apply(coalescer, colors);
                return;
            }
            if (coalesce) {
                // 保守合并不保证不引入溢出。一旦真溢出，关掉合并整轮重来，
                // 退回已验证的 B1 行为，而不是在合并后的图上做溢出重写
                // （代表节点对应多个原始虚拟寄存器，重写语义会变复杂且易错）。
                coalesce = false;
                continue;
            }
            rewriteSpills(spilled);
        }
    }

    private InterferenceGraph build(Liveness liveness) {
        InterferenceGraph graph = new InterferenceGraph();
        for (RiscvBlock block : function.getBlocks()) {
            for (RiscvText instruction : block.getInstructions()) {
                for (Reg reg : instruction.defs()) {
                    if (regClass.covers(reg)) {
                        graph.addNode(reg);
                    }
                }
                for (Reg reg : instruction.uses()) {
                    if (regClass.covers(reg)) {
                        graph.addNode(reg);
                    }
                }
            }
        }

        for (RiscvBlock block : function.getBlocks()) {
            Set<Reg> live = new LinkedHashSet<>(liveness.liveOut(block));
            List<RiscvText> instructions = block.getInstructions();
            for (int i = instructions.size() - 1; i >= 0; i--) {
                RiscvText instruction = instructions.get(i);
                List<Reg> defs = filter(instruction.defs());
                List<Reg> uses = filter(instruction.uses());

                // reg-reg 传送：两端持有同一个值，可共用寄存器 —— 连边前先摘掉源，
                // 使二者不相邻。这是 B1 拿到高质量结果的关键（配合 pickColor 的偏好，
                // 能让 `mv a0, v` 退化成 `mv a0, a0` 被后处理删除）。
                if (instruction.isMove() && defs.size() == 1 && uses.size() == 1) {
                    graph.addMoveHint(defs.getFirst(), uses.getFirst());
                    live.remove(uses.getFirst());
                }

                for (Reg def : defs) {
                    for (Reg other : live) {
                        graph.addEdge(def, other);
                    }
                }
                live.removeAll(defs);
                live.addAll(uses);
            }
        }
        return graph;
    }

    private List<Reg> filter(List<Reg> registers) {
        List<Reg> result = new ArrayList<>(registers.size());
        for (Reg reg : registers) {
            if (regClass.covers(reg)) {
                result.add(reg);
            }
        }
        return result;
    }

    /**
     * {@code Σ 10^loopDepth}，按 def/use 出现点累加；短命溢出临时代价视为无穷。
     */
    private Map<Reg, Long> spillCosts(Coalescer coalescer) {
        Map<Reg, Long> costs = new HashMap<>();
        for (RiscvBlock block : function.getBlocks()) {
            long weight = weightOf(block.getLoopDepth());
            for (RiscvText instruction : block.getInstructions()) {
                accumulate(costs, instruction.defs(), weight, coalescer);
                accumulate(costs, instruction.uses(), weight, coalescer);
            }
        }
        for (Reg reg : rematerializableDefs().keySet()) {
            if (coalescer.resolve(reg) != reg) {
                continue;
            }
            costs.computeIfPresent(reg,
                    (key, cost) -> cost == Long.MAX_VALUE ? cost : Math.max(1, cost / REMAT_DISCOUNT));
        }
        for (Reg temp : spillTemps) {
            costs.put(coalescer.resolve(temp), Long.MAX_VALUE);
        }
        return costs;
    }

    private void accumulate(Map<Reg, Long> costs, List<Reg> registers, long weight,
                            Coalescer coalescer) {
        for (Reg reg : registers) {
            if (reg.isVirtual() && regClass.covers(reg)) {
                // 代价记在合并后的代表上：合并节点被溢出意味着所有成员一起落栈。
                costs.merge(coalescer.resolve(reg), weight,
                        (a, b) -> a == Long.MAX_VALUE ? a : a + b);
            }
        }
    }

    private static long weightOf(int loopDepth) {
        long weight = 1;
        for (int i = 0; i < Math.min(loopDepth, 8); i++) {
            weight *= 10;
        }
        return weight;
    }

    // ---- simplify / 乐观溢出 ----------------------------------------------

    /** 返回压栈顺序（后进先出即 select 顺序）。预着色节点从不入栈。 */
    private List<Reg> simplify(InterferenceGraph graph, Map<Reg, Long> costs) {
        Map<Reg, Integer> degree = new HashMap<>();
        Set<Reg> pending = new LinkedHashSet<>(graph.virtualNodes());
        for (Reg node : pending) {
            degree.put(node, graph.degree(node));
        }

        List<Reg> order = new ArrayList<>(pending.size());
        while (!pending.isEmpty()) {
            Reg chosen = null;
            for (Reg node : pending) {
                if (degree.get(node) < colorCount) {
                    chosen = node;
                    break;
                }
            }
            if (chosen == null) {
                // 全是高度数节点：按 cost/degree 最小者「乐观溢出」——它仍然入栈，
                // select 阶段可能因邻居重色而着色成功，只有真染不上才是 actual spill。
                double best = Double.MAX_VALUE;
                for (Reg node : pending) {
                    long cost = costs.getOrDefault(node, 1L);
                    if (cost == Long.MAX_VALUE) {
                        continue;
                    }
                    double score = (double) cost / Math.max(1, degree.get(node));
                    if (score < best) {
                        best = score;
                        chosen = node;
                    }
                }
                if (chosen == null) {
                    // 全是不可再溢出的短命临时：只能寄望乐观着色。
                    chosen = pending.iterator().next();
                }
            }
            pending.remove(chosen);
            order.add(chosen);
            for (Reg neighbor : graph.adjacent(chosen)) {
                if (pending.contains(neighbor)) {
                    degree.merge(neighbor, -1, Integer::sum);
                }
            }
        }
        return order;
    }

    // ---- select -----------------------------------------------------------

    private List<VirtReg> select(InterferenceGraph graph, Coalescer coalescer,
                                 List<Reg> order, Map<Reg, PhysReg> colors) {
        List<VirtReg> spilled = new ArrayList<>();
        for (int i = order.size() - 1; i >= 0; i--) {
            Reg node = order.get(i);
            Set<PhysReg> used = new HashSet<>();
            for (Reg neighbor : graph.adjacent(node)) {
                PhysReg color = neighbor instanceof PhysReg physical
                        ? physical : colors.get(neighbor);
                if (color != null) {
                    used.add(color);
                }
            }
            PhysReg picked = pickColor(graph, coalescer, node, used, colors);
            if (picked == null) {
                spilled.add((VirtReg) node);
            } else {
                colors.put(node, picked);
            }
        }
        return spilled;
    }

    /**
     * 优先复用 move 另一端已定的颜色（消掉那条 mv），否则按池序取第一个可用的
     * —— 池序是 caller-saved 在前，省下 prologue/epilogue 的存取。
     *
     * <p>合并已经把「必然同色」的 move 吃掉了，这里处理的是判据没过、
     * 但运气好仍能同色的那些。
     */
    private PhysReg pickColor(InterferenceGraph graph, Coalescer coalescer, Reg node,
                              Set<PhysReg> used, Map<Reg, PhysReg> colors) {
        for (Reg raw : graph.moveHints(node)) {
            Reg hint = coalescer.resolve(raw);
            PhysReg color = hint instanceof PhysReg physical ? physical : colors.get(hint);
            if (color != null && !used.contains(color) && regClass.pool().contains(color)) {
                return color;
            }
        }
        for (PhysReg candidate : regClass.pool()) {
            if (!used.contains(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    // ---- 应用着色 ---------------------------------------------------------

    private void apply(Coalescer coalescer, Map<Reg, PhysReg> colors) {
        for (RiscvBlock block : function.getBlocks()) {
            for (RiscvText instruction : block.getInstructions()) {
                Set<Reg> targets = new LinkedHashSet<>();
                for (Reg reg : instruction.defs()) {
                    if (reg.isVirtual() && regClass.covers(reg)) {
                        targets.add(reg);
                    }
                }
                for (Reg reg : instruction.uses()) {
                    if (reg.isVirtual() && regClass.covers(reg)) {
                        targets.add(reg);
                    }
                }
                for (Reg target : targets) {
                    // 被合并掉的虚拟寄存器没有自己的颜色，取其代表的。
                    Reg representative = coalescer.resolve(target);
                    PhysReg color = representative instanceof PhysReg physical
                            ? physical : colors.get(representative);
                    if (color == null) {
                        throw new IllegalStateException(
                                "unassigned register " + target + " in " + function.getName());
                    }
                    instruction.replaceReg(target, color);
                    if (regClass.isCalleeSaved(color)) {
                        markCalleeSaved(color);
                    }
                }
            }
        }
    }

    private void markCalleeSaved(PhysReg color) {
        if (color.isFloat()) {
            function.markUsedCalleeSaved(color.floatReg());
        } else {
            function.markUsedCalleeSaved(color.intReg());
        }
    }

    // ---- 溢出重写 ---------------------------------------------------------

    /**
     * 每个溢出值给一个独立栈槽（不按活跃性复用），def 后 store、use 前 reload，
     * 每处换成新建的短命虚拟寄存器。
     *
     * <p><b>可重算的值不落栈</b>：若该值唯一的定义是 {@code li 常量} 或
     * {@code la 全局地址}——两者都不读任何寄存器，因而在任何位置重算都得到同一个值——
     * 就把定义整条删掉，改在每个使用点前原地重算一份。
     * 省下的是一条 {@code sd}、一个栈槽，以及每次使用的 {@code ld} 换成一条 ALU 指令。
     *
     * <p><b>关键点</b>：同一条指令内 def 与 use 都是该值时（{@code seqz dst,dst}、
     * {@code add addr,addr,scaled}），两侧必须复用<b>同一个</b>临时。
     */
    private void rewriteSpills(List<VirtReg> spilled) {
        Map<Reg, RiscvText> rematerializable = rematerializableDefs();
        Map<VirtReg, RiscvText> remat = new HashMap<>();
        Map<VirtReg, FrameObject> slots = new HashMap<>();
        for (VirtReg reg : spilled) {
            RiscvText definition = rematerializable.get(reg);
            if (definition != null) {
                remat.put(reg, definition);
            } else {
                slots.put(reg, function.getFrame()
                        .create(FrameObject.Kind.SPILL, TrivialAllocator.bytesOf(reg.width())));
            }
        }
        Set<Reg> spilledSet = new HashSet<>(spilled);
        Set<RiscvText> droppedDefs = new HashSet<>(remat.values());

        for (RiscvBlock block : function.getBlocks()) {
            List<RiscvText> rewritten = new ArrayList<>();
            for (RiscvText instruction : block.getInstructions()) {
                if (droppedDefs.contains(instruction)) {
                    continue;               // 定义整条删掉，改在使用点重算
                }
                Map<VirtReg, VirtReg> temps = new HashMap<>();
                for (Reg use : List.copyOf(instruction.uses())) {
                    if (spilledSet.contains(use)) {
                        VirtReg original = (VirtReg) use;
                        VirtReg temp = temps.computeIfAbsent(original, this::newSpillTemp);
                        RiscvText definition = remat.get(original);
                        rewritten.add(definition != null
                                ? recompute(definition, temp)
                                : TrivialAllocator.loadSlot(
                                        temp, slots.get(original), original.width()));
                    }
                }
                List<RiscvText> stores = new ArrayList<>();
                for (Reg def : List.copyOf(instruction.defs())) {
                    if (spilledSet.contains(def) && !remat.containsKey(def)) {
                        VirtReg original = (VirtReg) def;
                        VirtReg temp = temps.computeIfAbsent(original, this::newSpillTemp);
                        stores.add(TrivialAllocator.storeSlot(
                                temp, slots.get(original), original.width()));
                    }
                }
                for (Map.Entry<VirtReg, VirtReg> entry : temps.entrySet()) {
                    instruction.replaceReg(entry.getKey(), entry.getValue());
                }
                rewritten.add(instruction);
                rewritten.addAll(stores);
            }
            block.replaceInstructions(rewritten);
        }
    }

    /**
     * 「只被定义一次，且那条定义不读任何寄存器」的虚拟寄存器 → 那条定义指令。
     *
     * <p>只认 {@code li} 与 {@code la}：它们的结果只取决于指令本身，
     * 搬到任何位置重算都得到同一个值。{@code FrameAddr} 也满足这一点，
     * 但它要等 {@code FrameLowering} 才定值，这里保守不碰。
     */
    private Map<Reg, RiscvText> rematerializableDefs() {
        Map<Reg, RiscvText> candidates = new HashMap<>();
        Set<Reg> disqualified = new HashSet<>();
        for (RiscvBlock block : function.getBlocks()) {
            for (RiscvText instruction : block.getInstructions()) {
                boolean cheap = instruction instanceof Li || instruction instanceof La;
                for (Reg def : instruction.defs()) {
                    if (!def.isVirtual() || !regClass.covers(def)) {
                        continue;
                    }
                    if (!cheap || candidates.put(def, instruction) != null) {
                        disqualified.add(def);      // 非 li/la，或有第二处定义
                    }
                }
            }
        }
        candidates.keySet().removeAll(disqualified);
        return candidates;
    }

    private static RiscvText recompute(RiscvText definition, Reg into) {
        if (definition instanceof Li li) {
            return new Li(into, li.getValue());
        }
        return new La(into, ((La) definition).getLabel());
    }

    private VirtReg newSpillTemp(VirtReg original) {
        VirtReg temp = function.newVirtReg(original.width());
        spillTemps.add(temp);
        return temp;
    }
}