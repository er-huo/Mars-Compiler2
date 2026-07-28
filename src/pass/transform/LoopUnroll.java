package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.FptosiInst;
import midend.llvm.instr.cal.SitofpInst;
import midend.llvm.instr.cal.ZextInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import midend.llvm.instr.other.PhiInst;
import pass.analysis.DominanceAnalysis;
import pass.analysis.LoopInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LoopUnroll extends TransformPass {

    private static final int FACTOR = 4;

    private static final int MAX_UNROLLED_SIZE = 500;

    private static final int MAX_UNROLLS_PER_FUNCTION = 30;

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    private final DominanceAnalysis dominanceAnalysis;

    public LoopUnroll(IrModule module, DominanceAnalysis dominanceAnalysis) {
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
            List<LoopInfo.Loop> loops =
                    LoopInfo.compute(function, dominanceAnalysis.getInfo(function));
            if (loops == null) {
                continue;
            }
            int budget = MAX_UNROLLS_PER_FUNCTION;
            for (LoopInfo.Loop loop : loops) {
                if (budget == 0) {
                    break;
                }
                if (unroll(function, loop)) {
                    budget--;
                    changed = true;
                }
            }
        }
        return changed;
    }

    private boolean unroll(IrFunction function, LoopInfo.Loop loop) {
        IrBlock block = loop.header();
        if (loop.body().size() != 1 || loop.latches().size() != 1
                || loop.latches().getFirst() != block) {
            return false;               // 只做旋转后的单块循环
        }
        if (!(block.getLast() instanceof BrInst branch)) {
            return false;
        }
        boolean trueBack = branch.getTrueBlock() == block;
        boolean falseBack = branch.getFalseBlock() == block;
        if (trueBack == falseBack) {
            return false;               // 必须恰好一条边回到自己
        }
        IrBlock exit = trueBack ? branch.getFalseBlock() : branch.getTrueBlock();

        List<PhiInst> phis = new ArrayList<>();
        List<IrInstruction> bodyInstructions = new ArrayList<>();
        for (IrInstruction instr : block.getInstructions()) {
            if (instr instanceof PhiInst phi) {
                phis.add(phi);
            } else if (instr != branch) {
                if (!isDuplicable(instr)) {
                    return false;
                }
                bodyInstructions.add(instr);
            }
        }
        if (bodyInstructions.isEmpty()
                || FACTOR * (bodyInstructions.size() + 1) > MAX_UNROLLED_SIZE) {
            return false;
        }

        // 第 0 份就是原块本身；再造 FACTOR-1 份，串成 block → C1 → … → C_{n-1} → block。
        List<IrBlock> copies = new ArrayList<>(FACTOR - 1);
        List<Map<IrValue, IrValue>> maps = new ArrayList<>(FACTOR);
        maps.add(new HashMap<>());      // 第 0 份不替换任何值

        for (int c = 1; c < FACTOR; c++) {
            IrBlock copy = new IrBlock(NAMES.getBlockName());
            Map<IrValue, IrValue> previous = maps.get(c - 1);
            Map<IrValue, IrValue> current = new HashMap<>();
            // 这一份看到的 Phi 值，是上一份算出来的「下一轮的值」。
            for (PhiInst phi : phis) {
                current.put(phi, resolve(phi.getIncomingValueFor(block), previous));
            }
            for (IrInstruction instr : bodyInstructions) {
                IrInstruction clone = cloneWith(instr, current);
                copy.addInstr(clone);
                current.put(instr, clone);
            }
            copies.add(copy);
            maps.add(current);
        }

        // 每一份末尾都留一个出口：条件成立进入下一份，否则离开循环。
        // 条件必须先取出来：第 0 份会把原终结指令拆掉，之后 getCond() 就取不到了。
        IrValue condition = branch.getCond();
        for (int c = 0; c < FACTOR; c++) {
            IrBlock from = c == 0 ? block : copies.get(c - 1);
            IrBlock next = c == FACTOR - 1 ? block : copies.get(c);
            IrValue current = resolve(condition, maps.get(c));
            BrInst terminator = trueBack
                    ? new BrInst(current, next, exit)
                    : new BrInst(current, exit, next);
            if (c == 0) {
                block.removeInstr(branch);
                branch.dropAllOperands();
            }
            from.addInstr(terminator);
        }

        // 回边现在来自最后一份。
        for (PhiInst phi : phis) {
            IrValue latest = resolve(phi.getIncomingValueFor(block), maps.get(FACTOR - 1));
            phi.removeIncoming(block);
            phi.addIncoming(latest, copies.getLast());
        }

        // 出口块新增了 FACTOR-1 条入边，每条各带自己那一份算出的值。
        for (IrInstruction instr : exit.getInstructions()) {
            if (!(instr instanceof PhiInst phi)) {
                break;
            }
            IrValue original = phi.getIncomingValueFor(block);
            if (original == null) {
                continue;
            }
            for (int c = 1; c < FACTOR; c++) {
                phi.addIncoming(resolve(original, maps.get(c)), copies.get(c - 1));
            }
        }

        ArrayList<IrBlock> blocks = function.getBlocks();
        blocks.addAll(blocks.indexOf(block) + 1, copies);
        return true;
    }

    private static IrValue resolve(IrValue value, Map<IrValue, IrValue> substitution) {
        IrValue mapped = substitution.get(value);
        return mapped == null ? value : mapped;
    }

    private static boolean isDuplicable(IrInstruction instr) {
        return instr instanceof BinaryOperator || instr instanceof CmpInst
                || instr instanceof ZextInst || instr instanceof SitofpInst
                || instr instanceof FptosiInst || instr instanceof GepInst
                || instr instanceof LoadInst || instr instanceof StoreInst
                || instr instanceof CallInst;
    }

    private static IrInstruction cloneWith(IrInstruction instr,
                                           Map<IrValue, IrValue> substitution) {
        String name = NAMES.getLocalName();
        if (instr instanceof BinaryOperator binary) {
            return new BinaryOperator(name, binary.getType(), binary.getOpType(),
                    resolve(binary.getLhs(), substitution),
                    resolve(binary.getRhs(), substitution));
        }
        if (instr instanceof CmpInst cmp) {
            return new CmpInst(name, cmp.getCmpType(), cmp.getOpType(),
                    resolve(cmp.getLhs(), substitution), resolve(cmp.getRhs(), substitution));
        }
        if (instr instanceof LoadInst load) {
            return new LoadInst(name, resolve(load.getPointer(), substitution));
        }
        if (instr instanceof StoreInst store) {
            return new StoreInst(resolve(store.getAddr(), substitution),
                    resolve(store.getValue(), substitution));
        }
        if (instr instanceof GepInst gep) {
            ArrayList<IrValue> index = new ArrayList<>(gep.getIndex().size());
            for (IrValue value : gep.getIndex()) {
                index.add(resolve(value, substitution));
            }
            return new GepInst(name, resolve(gep.getPointer(), substitution), index,
                    gep.hasLeadingZero());
        }
        if (instr instanceof ZextInst zext) {
            return new ZextInst(zext.getType(), name, resolve(zext.getValue(), substitution));
        }
        if (instr instanceof SitofpInst sitofp) {
            return new SitofpInst(sitofp.getType(), name,
                    resolve(sitofp.getValue(), substitution));
        }
        if (instr instanceof FptosiInst fptosi) {
            return new FptosiInst(fptosi.getType(), name,
                    resolve(fptosi.getValue(), substitution));
        }
        CallInst call = (CallInst) instr;
        ArrayList<IrValue> paras = new ArrayList<>(call.getParas().size());
        for (IrValue para : call.getParas()) {
            paras.add(resolve(para, substitution));
        }
        return new CallInst(name, call.getFunction(), paras);
    }
}