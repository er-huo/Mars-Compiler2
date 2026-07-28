package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.FptosiInst;
import midend.llvm.instr.cal.SitofpInst;
import midend.llvm.instr.cal.ZextInst;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import midend.llvm.instr.other.PhiInst;
import midend.llvm.type.basic.IrVoidType;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 函数内联：把内部、非递归、call-free 的小函数就地展开到调用点。
 */
public class FunctionInlining extends TransformPass {

    private static final int MAX_SINGLE_BLOCK_INSTRUCTIONS = 20;
    private static final int BASELINE_MULTI_SITE_INSTRUCTIONS = 64;
    private static final int MAX_MULTI_SITE_INSTRUCTIONS = 200;
    private static final int MAX_MULTI_SITE_CLONE_INSTRUCTIONS = 400;
    private static final int MAX_SINGLE_SITE_INSTRUCTIONS = 200;
    private static final int MAX_ROUNDS = 4;

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    public FunctionInlining(IrModule module) {
        super(module);
    }

    private record Site(IrFunction caller, CallInst call) { }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (int round = 0; round < MAX_ROUNDS; round++) {
            if (!runRound()) {
                break;
            }
            changed = true;
        }
        return changed;
    }

    private boolean runRound() {
        Map<IrFunction, List<Site>> plan = new LinkedHashMap<>();
        Map<IrFunction, List<Site>> sitesByCallee = collectSites();

        for (Map.Entry<IrFunction, List<Site>> entry : sitesByCallee.entrySet()) {
            IrFunction callee = entry.getKey();
            List<Site> sites = entry.getValue();
            if (isInlinable(callee) && withinBudget(callee, sites.size())) {
                plan.put(callee, sites);
            }
        }
        if (plan.isEmpty()) {
            return false;
        }

        for (Map.Entry<IrFunction, List<Site>> entry : plan.entrySet()) {
            for (Site site : entry.getValue()) {
                inline(site.caller(), site.call(), entry.getKey());
            }
        }
        removeDeadFunctions(plan.keySet());
        return true;
    }

    private Map<IrFunction, List<Site>> collectSites() {
        Map<IrFunction, List<Site>> sites = new LinkedHashMap<>();
        for (IrFunction caller : module.getFunctions()) {
            if (caller.isLibrary()) {
                continue;
            }
            for (IrBlock block : caller.getBlocks()) {
                for (IrInstruction instr : block.getInstructions()) {
                    if (instr instanceof CallInst call) {
                        sites.computeIfAbsent(call.getFunction(), key -> new ArrayList<>())
                                .add(new Site(caller, call));
                    }
                }
            }
        }
        return sites;
    }

    private void removeDeadFunctions(Iterable<IrFunction> candidates) {
        Map<IrFunction, List<Site>> remaining = collectSites();
        for (IrFunction callee : candidates) {
            if (!isExternallyVisible(callee) && !remaining.containsKey(callee)) {
                module.getFunctions().remove(callee);
            }
        }
    }

    private static boolean isExternallyVisible(IrFunction function) {
        return "@main".equals(function.getName());
    }

    private boolean isInlinable(IrFunction callee) {
        if (callee.isLibrary() || callee.isVarArg() || isExternallyVisible(callee)
                || callee.getArguments() == null || callee.getBlocks().isEmpty()) {
            return false;
        }
        // entry 有 Phi 意味着存在跳回 entry 的边；克隆后调用方还要给它补 incoming，保守拒绝。
        if (callee.getBlocks().getFirst().getFirst() instanceof PhiInst) {
            return false;
        }
        int returns = 0;
        for (IrBlock block : callee.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof CallInst) {
                    return false;       // 非叶子：从结构上排除一切递归展开
                }
                if (instr instanceof RetInst) {
                    returns++;
                } else if (!(instr instanceof AllocaInst) && !isCloneable(instr)) {
                    return false;       // fail-closed：不认识的指令类整个候选放弃
                }
            }
        }
        return returns > 0;
    }

    private boolean withinBudget(IrFunction callee, int siteCount) {
        int size = effectiveInstructions(callee);
        if (isSingleBlockSingleReturn(callee)) {
            return size <= MAX_SINGLE_BLOCK_INSTRUCTIONS;
        }
        if (siteCount <= 1) {
            return size <= MAX_SINGLE_SITE_INSTRUCTIONS;
        }
        if (size <= BASELINE_MULTI_SITE_INSTRUCTIONS) {
            return true;
        }
        return size <= MAX_MULTI_SITE_INSTRUCTIONS
                && (long) size * siteCount <= MAX_MULTI_SITE_CLONE_INSTRUCTIONS;
    }

    private static boolean isSingleBlockSingleReturn(IrFunction callee) {
        if (callee.getBlocks().size() != 1) {
            return false;
        }
        int returns = 0;
        for (IrInstruction instr : callee.getBlocks().getFirst().getInstructions()) {
            if (instr instanceof RetInst) {
                returns++;
            }
        }
        return returns == 1;
    }

    private static int effectiveInstructions(IrFunction callee) {
        int total = 0;
        for (IrBlock block : callee.getBlocks()) {
            total += block.size();
        }
        return total;
    }

    private void inline(IrFunction caller, CallInst call, IrFunction callee) {
        IrBlock origin = call.getBlock();
        IrBlock continuation = splitAfter(origin, call);

        Map<IrValue, IrValue> map = new HashMap<>();
        List<IrArgument> formals = callee.getArguments();
        List<IrValue> actuals = call.getParas();
        for (int i = 0; i < formals.size(); i++) {
            map.put(formals.get(i), actuals.get(i));
        }

        List<IrBlock> clonedBlocks = new ArrayList<>();
        for (IrBlock source : callee.getBlocks()) {
            IrBlock clone = new IrBlock(NAMES.getBlockName());
            map.put(source, clone);
            clonedBlocks.add(clone);
        }

        List<IrInstruction> clones = new ArrayList<>();
        List<IrBlock> returnBlocks = new ArrayList<>();
        List<IrValue> returnValues = new ArrayList<>();
        IrBlock entry = caller.getBlocks().getFirst();

        // 第一遍：克隆指令，操作数暂时仍指向被调方的原值。
        for (IrBlock source : callee.getBlocks()) {
            IrBlock target = (IrBlock) map.get(source);
            for (IrInstruction instr : source.getInstructions()) {
                if (instr instanceof AllocaInst alloca) {
                    // 统一放到调用方 entry 首部，保持「alloca 聚在 entry 首」的全局不变式。
                    AllocaInst clone =
                            new AllocaInst(alloca.getAllocateType(), NAMES.getLocalName());
                    entry.linkAtHead(clone);
                    map.put(alloca, clone);
                } else if (instr instanceof RetInst ret) {
                    returnBlocks.add(target);
                    returnValues.add(ret.getValue());
                    target.addInstr(new JumpInst(continuation));
                } else {
                    IrInstruction clone = cloneShallow(instr);
                    target.addInstr(clone);
                    map.put(instr, clone);
                    clones.add(clone);
                }
            }
        }

        // 第二遍：把操作数整体重定向到克隆体。
        for (IrInstruction clone : clones) {
            for (int i = 0; i < clone.getOperandCount(); i++) {
                IrValue mapped = map.get(clone.getOperand(i));
                if (mapped != null) {
                    clone.setOperand(i, mapped);
                }
            }
        }

        // 第三遍：合并返回值（此时 map 已完整）。
        IrValue result = mergeReturns(callee, continuation, returnBlocks, returnValues, map);

        origin.addInstr(new JumpInst(clonedBlocks.getFirst()));
        if (result != null) {
            call.replaceAllUsesWith(result);
        }
        call.removeFromBlock();

        List<IrBlock> blocks = caller.getBlocks();
        int index = blocks.indexOf(origin) + 1;
        blocks.addAll(index, clonedBlocks);
        blocks.add(index + clonedBlocks.size(), continuation);
    }

    /**
     * 在 {@code call} 之后切开 {@code origin}：其后的指令整体搬进新的 continuation 块。
     */
    private IrBlock splitAfter(IrBlock origin, CallInst call) {
        IrBlock continuation = new IrBlock(NAMES.getBlockName());
        List<IrInstruction> tail = new ArrayList<>();
        for (IrInstruction cur = call.getNext(); cur != null; cur = cur.getNext()) {
            tail.add(cur);
        }
        for (IrInstruction instr : tail) {
            origin.removeInstr(instr);
            continuation.addInstr(instr);
        }
        for (IrBlock successor : continuation.getSuccessors()) {
            for (IrInstruction instr : successor.getInstructions()) {
                if (instr instanceof PhiInst phi) {
                    phi.replaceOperand(origin, continuation);
                } else {
                    break;
                }
            }
        }
        return continuation;
    }

    /**
     * 多返回点用一个 Phi 在 continuation 块首合并——rv64 在它那一层用「返回槽 alloca +
     * 每个 ret 写槽 + join 块 load」模拟 φ，我们直接用 φ，省一次栈往返。
     */
    private IrValue mergeReturns(IrFunction callee, IrBlock continuation,
                                 List<IrBlock> returnBlocks, List<IrValue> returnValues,
                                 Map<IrValue, IrValue> map) {
        if (callee.getType() instanceof IrVoidType) {
            return null;
        }
        if (returnBlocks.size() == 1) {
            return mapped(returnValues.getFirst(), map);
        }
        PhiInst phi = new PhiInst(callee.getType(), NAMES.getLocalName());
        for (int i = 0; i < returnBlocks.size(); i++) {
            phi.addIncoming(mapped(returnValues.get(i), map), returnBlocks.get(i));
        }
        continuation.linkAtHead(phi);
        return phi;
    }

    private static IrValue mapped(IrValue value, Map<IrValue, IrValue> map) {
        IrValue result = map.get(value);
        return result == null ? value : result;
    }

    private boolean isCloneable(IrInstruction instr) {
        return instr instanceof BinaryOperator || instr instanceof CmpInst
                || instr instanceof LoadInst || instr instanceof StoreInst
                || instr instanceof GepInst || instr instanceof ZextInst
                || instr instanceof SitofpInst || instr instanceof FptosiInst
                || instr instanceof PhiInst || instr instanceof JumpInst
                || instr instanceof BrInst;
    }

    private IrInstruction cloneShallow(IrInstruction instr) {
        String name = NAMES.getLocalName();
        if (instr instanceof BinaryOperator binary) {
            return new BinaryOperator(name, binary.getType(), binary.getOpType(),
                    binary.getLhs(), binary.getRhs());
        }
        if (instr instanceof CmpInst cmp) {
            return new CmpInst(name, cmp.getCmpType(), cmp.getOpType(),
                    cmp.getLhs(), cmp.getRhs());
        }
        if (instr instanceof LoadInst load) {
            return new LoadInst(name, load.getPointer());
        }
        if (instr instanceof StoreInst store) {
            return new StoreInst(store.getAddr(), store.getValue());
        }
        if (instr instanceof GepInst gep) {
            return new GepInst(name, gep.getPointer(), gep.getIndex(), gep.hasLeadingZero());
        }
        if (instr instanceof ZextInst zext) {
            return new ZextInst(zext.getType(), name, zext.getValue());
        }
        if (instr instanceof SitofpInst sitofp) {
            return new SitofpInst(sitofp.getType(), name, sitofp.getValue());
        }
        if (instr instanceof FptosiInst fptosi) {
            return new FptosiInst(fptosi.getType(), name, fptosi.getValue());
        }
        if (instr instanceof PhiInst phi) {
            PhiInst clone = new PhiInst(phi.getType(), name);
            for (int i = 0; i < phi.getIncomingCount(); i++) {
                clone.addIncoming(phi.getIncomingValue(i), phi.getIncomingBlock(i));
            }
            return clone;
        }
        if (instr instanceof JumpInst jump) {
            return new JumpInst(jump.getTargetBlock());
        }
        if (instr instanceof BrInst br) {
            return new BrInst(br.getCond(), br.getTrueBlock(), br.getFalseBlock());
        }
        throw new IllegalStateException("unmodeled instruction in inlining: " + instr);
    }
}