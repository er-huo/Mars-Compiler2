package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.Use;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import midend.llvm.instr.other.PhiInst;
import pass.transform.algebra.Constants;
import pass.transform.algebra.Identities;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;
import pass.analysis.AliasAnalysis;
import pass.analysis.ConstantMemory;
import pass.tpass.TransformPass;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class SparseConditionalConstantPropagation extends TransformPass {

    public SparseConditionalConstantPropagation(IrModule module) {
        super(module);
    }


    private static final class Lattice {
        static final Lattice TOP = new Lattice(null, null);
        static final Lattice BOTTOM = new Lattice(null, null);

        final IrConstant constant;
        private final Object key;

        private Lattice(IrConstant constant, Object key) {
            this.constant = constant;
            this.key = key;
        }

        static Lattice of(IrConstant constant) {
            return new Lattice(constant, Constants.valueKey(constant));
        }

        boolean isTop() {
            return this == TOP;
        }

        boolean isConst() {
            return constant != null;
        }

        boolean sameAs(Lattice other) {
            if (this == other) {
                return true;
            }
            return isConst() && other.isConst() && Objects.equals(key, other.key);
        }

        static Lattice meet(Lattice a, Lattice b) {
            if (a.isTop()) {
                return b;
            }
            if (b.isTop()) {
                return a;
            }
            return a.sameAs(b) ? a : BOTTOM;
        }
    }

    private record Edge(IrBlock from, IrBlock to) { }

    private final Map<IrValue, Lattice> lattice = new HashMap<>();
    private final Set<Edge> executable = new HashSet<>();
    private final Set<IrBlock> reachable = new HashSet<>();
    private final Deque<Edge> flowWorklist = new ArrayDeque<>();
    private final Deque<IrValue> ssaWorklist = new ArrayDeque<>();
    private AliasAnalysis alias;

    @Override
    public boolean transform() {
        alias = new AliasAnalysis();
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            changed |= runFunction(function);
        }
        return changed;
    }

    private boolean runFunction(IrFunction function) {
        lattice.clear();
        executable.clear();
        reachable.clear();
        flowWorklist.clear();
        ssaWorklist.clear();

        solve(function);

        boolean changed = applyConstants(function);
        changed |= foldBranches(function);
        changed |= removeUnreachableBlocks(function);
        changed |= simplifyToFixpoint(function);
        return changed;
    }

    private void solve(IrFunction function) {
        flowWorklist.add(new Edge(null, function.getBlocks().getFirst()));
        while (!flowWorklist.isEmpty() || !ssaWorklist.isEmpty()) {
            while (!flowWorklist.isEmpty()) {
                Edge edge = flowWorklist.poll();
                if (!executable.add(edge)) {
                    continue;
                }
                // 新点亮一条入边就可能让 Phi 的 meet 结果下降，必须无条件重算。
                for (IrInstruction instr: edge.to().getInstructions()) {
                    if (instr instanceof PhiInst phi) {
                        visitPhi(phi);
                    } else {
                        break;
                    }
                }
                if (reachable.add(edge.to())) {
                    for (IrInstruction instr: edge.to().getInstructions()) {
                        if (!(instr instanceof PhiInst)) {
                            visit(instr);
                        }
                    }
                }
            }
            while (!ssaWorklist.isEmpty()) {
                IrValue value = ssaWorklist.poll();
                for (Use use : new ArrayList<>(value.getUses())) {
                    if (use.getUser() instanceof IrInstruction user
                            && user.getBlock() != null
                            && reachable.contains(user.getBlock())) {
                        visit(user);
                    }
                }
            }
        }
    }

    private void visit(IrInstruction instruction) {
        if (instruction instanceof PhiInst phi) {
            visitPhi(phi);
        } else if (instruction instanceof JumpInst jump) {
            addFlowEdge(instruction.getBlock(), jump.getTargetBlock());
        } else if (instruction instanceof BrInst br) {
            visitBranch(br);
        } else if (instruction instanceof RetInst || instruction instanceof StoreInst) {
            // 无结果值，也无后继。
        } else {
            setLattice(instruction, evaluate(instruction));
        }
    }

    private void visitPhi(PhiInst phi) {
        Lattice result = Lattice.TOP;
        for (int i = 0; i < phi.getIncomingCount(); i++) {
            IrBlock pred = phi.getIncomingBlock(i);
            if (!executable.contains(new Edge(pred, phi.getBlock()))) {
                continue;
            }
            result = Lattice.meet(result, latticeOf(phi.getIncomingValue(i)));
            if (result == Lattice.BOTTOM) {
                break;
            }
        }
        setLattice(phi, result);
    }

    private void visitBranch(BrInst br) {
        IrBlock from = br.getBlock();
        Lattice cond = latticeOf(br.getCond());
        if (cond.isTop()) {
            return;
        }
        if (cond.isConst()) {
            Integer taken = Constants.intOf(cond.constant);
            if (taken != null) {
                addFlowEdge(from, taken != 0 ? br.getTrueBlock() : br.getFalseBlock());
                return;
            }
        }
        addFlowEdge(from, br.getTrueBlock());
        addFlowEdge(from, br.getFalseBlock());
    }

    private Lattice evaluate(IrInstruction instruction) {
        if (instruction instanceof LoadInst load) {
            return evaluateLoad(load);
        }
        if (instruction instanceof CallInst || instruction instanceof AllocaInst
                || instruction instanceof GepInst) {
            return Lattice.BOTTOM;
        }
        for (int i = 0; i < instruction.getOperandCount(); i++) {
            Lattice operand = latticeOf(instruction.getOperand(i));
            if (operand.isTop()) {
                return Lattice.TOP;         // 还有操作数没定，继续等
            }
            if (!operand.isConst()) {
                return Lattice.BOTTOM;
            }
        }
        IrConstant folded = Constants.fold(instruction);
        return folded == null ? Lattice.BOTTOM : Lattice.of(folded);
    }

    private Lattice evaluateLoad(LoadInst load) {
        if (!alias.isReadOnly(load.getPointer())) {
            return Lattice.BOTTOM;
        }
        IrValue pointer = load.getPointer();
        int flat = 0;
        while (pointer instanceof GepInst gep) {
            IrType stepped = referenceTypeOf(gep.getPointer());
            ArrayList<IrValue> indices = gep.getIndex();
            for (int i = 0; i < indices.size(); i++) {
                Lattice index = latticeOf(indices.get(i));
                if (index.isTop()) {
                    return Lattice.TOP;             // 下标还没定，等下一轮
                }
                Integer value = index.isConst() ? Constants.intOf(index.constant) : null;
                if (value == null) {
                    return Lattice.BOTTOM;
                }
                if (i == 0 && !gep.hasLeadingZero()) {
                    // 不带前导 0：第一个下标是**指针算术**，步长是整个被指类型，类型不变
                    flat += value * ConstantMemory.scalarCount(stepped);
                } else {
                    if (!(stepped instanceof IrArrayType array)) {
                        return Lattice.BOTTOM;
                    }
                    stepped = array.getElementType();
                    flat += value * ConstantMemory.scalarCount(stepped);
                }
            }
            pointer = gep.getPointer();
        }
        if (!(pointer instanceof IrGlobalValue global)) {
            return Lattice.BOTTOM;
        }
        IrConstant value = ConstantMemory.elementAt(global.getValue(),
                referenceTypeOf(global), flat);
        return value == null ? Lattice.BOTTOM : Lattice.of(value);
    }

    private static IrType referenceTypeOf(IrValue pointer) {
        return ((IrPointerType) pointer.getType()).getReferenceType();
    }

    private Lattice latticeOf(IrValue value) {
        if (value instanceof IrConstant constant) {
            return Lattice.of(constant);
        }
        if (value instanceof IrInstruction) {
            return lattice.getOrDefault(value, Lattice.TOP);
        }
        return Lattice.BOTTOM;
    }

    private void setLattice(IrValue value, Lattice next) {
        Lattice prev = lattice.getOrDefault(value, Lattice.TOP);
        if (prev.sameAs(next)) {
            return;
        }
        lattice.put(value, next);
        ssaWorklist.add(value);
    }

    private void addFlowEdge(IrBlock from, IrBlock to) {
        if (from != null && to != null) {
            flowWorklist.add(new Edge(from, to));
        }
    }

    private boolean applyConstants(IrFunction function) {
        boolean changed = false;
        for (IrBlock block: new ArrayList<>(function.getBlocks())) {
            if (!reachable.contains(block)) {
                continue;
            }
            for (IrInstruction instr: block.getInstructions()) {
                Lattice value = lattice.get(instr);
                if (value == null || !value.isConst()) {
                    continue;   // TOP 只可能出现在不可达代码里
                }
                instr.replaceAllUsesWith(value.constant);
                instr.removeFromBlock();
                changed = true;
            }
        }
        return changed;
    }

    private boolean foldBranches(IrFunction function) {
        boolean changed = false;
        for (IrBlock block: new ArrayList<>(function.getBlocks())) {
            if (!reachable.contains(block) || !(block.getLast() instanceof BrInst br)) {
                continue;
            }
            Integer cond = Constants.intOf(br.getCond());
            if (cond == null) {
                continue;
            }
            IrBlock taken = cond != 0 ? br.getTrueBlock() : br.getFalseBlock();
            IrBlock dropped = cond != 0 ? br.getFalseBlock() : br.getTrueBlock();
            br.removeFromBlock();
            block.addInstr(new JumpInst(taken));
            // 两个后继相同则这条边并没有消失，不能动 Phi。
            if (dropped != taken) {
                removeIncomingFrom(dropped, block);
            }
            changed = true;
        }
        return changed;
    }

    private boolean removeUnreachableBlocks(IrFunction function) {
        List<IrBlock> dead = new ArrayList<>();
        for (IrBlock block: function.getBlocks()) {
            if (!reachable.contains(block)) {
                dead.add(block);
            }
        }
        if (dead.isEmpty()) {
            return false;
        }
        for (IrBlock block: dead) {
            // 先摘掉活块 Phi 里对本块的引用，再删指令，避免留下悬挂 incoming。
            for (IrBlock successor: new ArrayList<>(block.getSuccessors())) {
                if (reachable.contains(successor)) {
                    removeIncomingFrom(successor, block);
                }
            }
        }
        for (IrBlock block: dead) {
            for (IrInstruction instr: block.getInstructions()) {
                instr.removeFromBlock();
            }
        }
        function.getBlocks().removeAll(dead);
        return true;
    }

    private void removeIncomingFrom(IrBlock block, IrBlock pred) {
        for (IrInstruction instr: block.getInstructions()) {
            if (instr instanceof PhiInst phi) {
                phi.removeIncoming(pred);
            } else {
                break;
            }
        }
    }

    private boolean simplifyToFixpoint(IrFunction function) {
        Deque<IrInstruction> worklist = new ArrayDeque<>();
        for (IrBlock block : function.getBlocks()) {
            worklist.addAll(block.getInstructions());
        }

        boolean changed = false;
        int guard = 0;
        while (!worklist.isEmpty()) {
            if (++guard > 1_000_000) {
                throw new IllegalStateException(
                        "SCCP simplification did not converge in " + function.getName());
            }
            IrInstruction instr = worklist.poll();
            if (instr.getBlock() == null) {
                continue;
            }
            IrValue replacement = Constants.fold(instr);
            if (replacement == null) {
                replacement = Identities.simplify(instr);
            }
            if (replacement == null || replacement == instr) {
                // 折不掉也化简不掉，再试规范化：把常量挪到右操作数。
                // 这是**就地改写**，指令留着但形状变了，上面两条下一轮可能就够得着了。
                if (Identities.canonicalize(instr)) {
                    requeueUsers(worklist, instr);
                    worklist.add(instr);
                    changed = true;
                }
                continue;
            }
            requeueUsers(worklist, instr);
            instr.replaceAllUsesWith(replacement);
            instr.removeFromBlock();
            changed = true;
        }
        return changed;
    }

    private static void requeueUsers(Deque<IrInstruction> worklist, IrInstruction instr) {
        for (Use use : new ArrayList<>(instr.getUses())) {
            if (use.getUser() instanceof IrInstruction user) {
                worklist.add(user);
            }
        }
    }
}