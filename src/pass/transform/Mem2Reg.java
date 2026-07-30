package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.Use;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.PhiInst;
import midend.llvm.type.IrType;
import pass.analysis.DominanceAnalysis;
import pass.analysis.DominanceInfo;
import pass.tpass.TransformPass;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Mem2Reg extends TransformPass {
    private final DominanceAnalysis dominanceAnalysis;
    private final NameAllocator nameAllocator = NameAllocator.getInstance();

    public Mem2Reg(IrModule module, DominanceAnalysis dominanceAnalysis) {
        super(module);
        this.dominanceAnalysis = dominanceAnalysis;
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            changed |= promoteFunction(function);
        }
        return changed;
    }

    private boolean promoteFunction(IrFunction function) {
        List<AllocaInst> promotable = collectPromotableAllocas(function);
        if (promotable.isEmpty()) {
            return false;
        }
        DominanceInfo dominance = dominanceAnalysis.getInfo(function);

        Map<IrBlock, List<PhiInst>> blockPhis = new HashMap<>();
        Map<PhiInst, AllocaInst> phiToAlloca = new HashMap<>();
        insertPhis(promotable, dominance, blockPhis, phiToAlloca);

        Set<IrInstruction> toDelete = new HashSet<>();
        Map<AllocaInst, Deque<IrValue>> reachingDef = new HashMap<>();
        for (AllocaInst alloca : promotable) {
            reachingDef.put(alloca, new ArrayDeque<>());
        }
        Set<AllocaInst> promotableSet = new HashSet<>(promotable);
        rename(function.getBlocks().getFirst(), dominance,
                promotableSet, blockPhis, phiToAlloca, reachingDef, toDelete);

        for (IrInstruction instr : toDelete) {
            instr.removeFromBlock();
        }
        for (AllocaInst alloca : promotable) {
            alloca.removeFromBlock();
        }
        return true;
    }


    private List<AllocaInst> collectPromotableAllocas(IrFunction function) {
        List<AllocaInst> result = new ArrayList<>();
        IrBlock entry = function.getBlocks().getFirst();
        for (IrInstruction instr : entry.getInstructions()) {
            if (instr instanceof AllocaInst alloca && isPromotable(alloca, entry)) {
                result.add(alloca);
            }
        }
        return result;
    }

    private boolean isPromotable(AllocaInst alloca, IrBlock entry) {
        IrType type = alloca.getAllocateType();
        if (type.isFloat() || type.isInt()) {
            return true;
        }
        if (!type.isPointer()) {
            return false;
        }
        StoreInst only = null;
        for (Use use: alloca.getUses()) {
            if (use.getUser() instanceof StoreInst store && store.getAddr() == alloca) {
                if (only != null || store.getBlock() != entry) {
                    return false;
                }
                only = store;
            } else if (!(use.getUser() instanceof LoadInst load
                    && load.getPointer() == alloca)) {
                return false;
            }
        }
        return only != null;
    }

    private void insertPhis(List<AllocaInst> promotable, DominanceInfo dominance,
                            Map<IrBlock, List<PhiInst>> blockPhis,
                            Map<PhiInst, AllocaInst> phiToAlloca) {
        for (AllocaInst alloca: promotable) {
            Set<IrBlock> defBlocks = storeBlocksOf(alloca);
            Set<IrBlock> hasPhi = new HashSet<>();
            Deque<IrBlock> worklist = new ArrayDeque<>(defBlocks);
            while (!worklist.isEmpty()) {
                IrBlock def = worklist.removeLast();
                for (IrBlock frontier : dominance.getFrontier(def)) {
                    if (hasPhi.add(frontier)) {
                        PhiInst phi = new PhiInst(alloca.getAllocateType(),
                                nameAllocator.getLocalName());
                        frontier.linkAtHead(phi);
                        blockPhis.computeIfAbsent(frontier, k -> new ArrayList<>()).add(phi);
                        phiToAlloca.put(phi, alloca);
                        worklist.addLast(frontier);   // 不能省略 -> phi 是新定义
                    }
                }
            }
        }
    }

    private Set<IrBlock> storeBlocksOf(AllocaInst alloca) {
        Set<IrBlock> blocks = new HashSet<>();
        for (Use use: alloca.getUses()) {
            if (use.getUser() instanceof StoreInst store) {
                blocks.add(store.getBlock());
            }
        }
        return blocks;
    }

    private void rename(IrBlock block, DominanceInfo dominance,
                        Set<AllocaInst> promotable,
                        Map<IrBlock, List<PhiInst>> blockPhis,
                        Map<PhiInst, AllocaInst> phiToAlloca,
                        Map<AllocaInst, Deque<IrValue>> reachingDef,
                        Set<IrInstruction> toDelete) {
        Map<AllocaInst, Integer> pushCount = new HashMap<>();

        for (PhiInst phi : blockPhis.getOrDefault(block, List.of())) {
            AllocaInst alloca = phiToAlloca.get(phi);
            reachingDef.get(alloca).push(phi);
            pushCount.merge(alloca, 1, Integer::sum);
        }

        for (IrInstruction instr: block.getInstructions()) {
            if (instr instanceof LoadInst load
                    && load.getPointer() instanceof AllocaInst a && promotable.contains(a)) {
                load.replaceAllUsesWith(currentValue(a, reachingDef));
                toDelete.add(load);
            } else if (instr instanceof StoreInst store
                    && store.getAddr() instanceof AllocaInst a && promotable.contains(a)) {
                reachingDef.get(a).push(store.getValue());
                pushCount.merge(a, 1, Integer::sum);
                toDelete.add(store);
            }
        }

        for (IrBlock successor: block.getSuccessors()) {
            for (PhiInst phi: blockPhis.getOrDefault(successor, List.of())) {
                AllocaInst alloca = phiToAlloca.get(phi);
                phi.addIncoming(currentValue(alloca, reachingDef), block);
            }
        }

        for (IrBlock child: dominance.getChildren(block)) {
            rename(child, dominance, promotable, blockPhis, phiToAlloca, reachingDef, toDelete);
        }

        for (Map.Entry<AllocaInst, Integer> entry: pushCount.entrySet()) {
            Deque<IrValue> stack = reachingDef.get(entry.getKey());
            for (int i = 0; i < entry.getValue(); i++) {
                stack.pop();
            }
        }
    }


     // 应该不会出现这种情况，除非 int a; 之后也没有 a = . 然后直接调用
    private IrValue currentValue(AllocaInst alloca, Map<AllocaInst, Deque<IrValue>> reachingDef) {
        Deque<IrValue> stack = reachingDef.get(alloca);
        if (stack.isEmpty()) {
            return alloca.getAllocateType().zero();
        }
        return stack.peek();
    }
}