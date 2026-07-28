package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.NameAllocator;
import midend.llvm.Use;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.ZextInst;
import midend.llvm.instr.other.PhiInst;
import pass.analysis.DominanceAnalysis;
import pass.analysis.LoopInfo;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LoopRotate extends TransformPass {

    /** 每个函数最多旋转多少个循环——正常等于循环数，这里只做失控保护。 */
    private static final int MAX_ROUNDS = 64;

    private static final NameAllocator NAMES = NameAllocator.getInstance();

    public LoopRotate(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            changed |= rotateFunction(function);
        }
        return changed;
    }

    private boolean rotateFunction(IrFunction function) {
        boolean changed = false;
        for (int round = 0; round < MAX_ROUNDS; round++) {
            DominanceAnalysis dominance = new DominanceAnalysis(module);
            dominance.analyse();
            List<LoopInfo.Loop> loops =
                    LoopInfo.compute(function, dominance.getInfo(function));
            if (loops == null) {
                return changed;
            }
            // 由内向外：最内层最热，也最可能满足条件。
            loops.sort((a, b) -> Integer.compare(b.depth(), a.depth()));
            boolean progressed = false;
            for (LoopInfo.Loop loop : loops) {
                if (rotate(function, loop)) {
                    progressed = true;
                    break;
                }
            }
            if (!progressed) {
                return changed;
            }
            changed = true;
        }
        return changed;
    }

    private boolean rotate(IrFunction function, LoopInfo.Loop loop) {
        IrBlock header = loop.header();
        IrBlock preheader = loop.preheader();
        if (preheader == null || loop.latches().size() != 1) {
            return false;
        }
        IrBlock latch = loop.latches().getFirst();
        if (latch == header || !(header.getLast() instanceof BrInst branch)) {
            return false;
        }
        boolean trueInside = loop.body().contains(branch.getTrueBlock());
        boolean falseInside = loop.body().contains(branch.getFalseBlock());
        if (trueInside == falseInside) {
            return false;               // 两个后继同进同出，不是循环判定
        }
        IrBlock body = trueInside ? branch.getTrueBlock() : branch.getFalseBlock();
        IrBlock exit = trueInside ? branch.getFalseBlock() : branch.getTrueBlock();
        if (body.getPredecessors().size() != 1) {
            return false;               // 迁过去的 Phi 会缺入口
        }

        List<IrInstruction> computation = new ArrayList<>();
        for (IrInstruction instr : header.getInstructions()) {
            if (instr instanceof PhiInst || instr == branch) {
                continue;
            }
            if (!isDuplicable(instr) || !usedOnlyIn(instr, header)) {
                return false;
            }
            computation.add(instr);
        }

        Map<IrValue, IrValue> fromPreheader = new HashMap<>();
        Map<IrValue, IrValue> fromLatch = new HashMap<>();
        for (IrInstruction instr : header.getInstructions()) {
            if (!(instr instanceof PhiInst phi)) {
                break;                  // Phi 恒在块首
            }
            fromPreheader.put(phi, phi.getIncomingValueFor(preheader));
            fromLatch.put(phi, phi.getIncomingValueFor(latch));
        }

        IrValue guard = duplicate(computation, branch.getCond(), preheader, fromPreheader);
        IrValue repeat = duplicate(computation, branch.getCond(), latch, fromLatch);

        // 出口块的 Phi：原来那一条来自 header 的入边，拆成 preheader 与 latch 两条。
        for (IrInstruction instr : exit.getInstructions()) {
            if (!(instr instanceof PhiInst phi)) {
                break;
            }
            IrValue incoming = phi.getIncomingValueFor(header);
            if (incoming == null) {
                continue;
            }
            phi.removeIncoming(header);
            phi.addIncoming(resolve(incoming, fromPreheader), preheader);
            phi.addIncoming(resolve(incoming, fromLatch), latch);
        }

        // header 的 Phi 迁到 body 块首，入边（preheader / latch）恰好就是 body 的新前驱。
        List<IrInstruction> phis = new ArrayList<>();
        for (IrInstruction instr : header.getInstructions()) {
            if (!(instr instanceof PhiInst)) {
                break;
            }
            phis.add(instr);
        }
        for (int i = phis.size() - 1; i >= 0; i--) {
            IrInstruction phi = phis.get(i);
            header.removeInstr(phi);
            body.linkAtHead(phi);
        }

        replaceTerminator(preheader, new BrInst(guard, body, exit));
        replaceTerminator(latch, new BrInst(repeat, body, exit));

        for (IrInstruction instr : header.getInstructions()) {
            instr.removeFromBlock();
        }
        function.getBlocks().remove(header);
        return true;
    }

    /** 把 header 的计算复制到 {@code target} 的终结指令之前，返回复制后的条件值。 */
    private static IrValue duplicate(List<IrInstruction> computation, IrValue condition,
                                     IrBlock target, Map<IrValue, IrValue> substitution) {
        for (IrInstruction instr : computation) {
            IrInstruction clone = cloneWith(instr, substitution);
            target.insertBefore(target.getLast(), clone);
            substitution.put(instr, clone);
        }
        return resolve(condition, substitution);
    }

    private static IrValue resolve(IrValue value, Map<IrValue, IrValue> substitution) {
        IrValue mapped = substitution.get(value);
        return mapped == null ? value : mapped;
    }

    private static IrInstruction cloneWith(IrInstruction instr,
                                           Map<IrValue, IrValue> substitution) {
        String name = NAMES.getLocalName();
        if (instr instanceof CmpInst cmp) {
            return new CmpInst(name, cmp.getCmpType(), cmp.getOpType(),
                    resolve(cmp.getLhs(), substitution), resolve(cmp.getRhs(), substitution));
        }
        if (instr instanceof BinaryOperator binary) {
            return new BinaryOperator(name, binary.getType(), binary.getOpType(),
                    resolve(binary.getLhs(), substitution),
                    resolve(binary.getRhs(), substitution));
        }
        ZextInst zext = (ZextInst) instr;
        return new ZextInst(zext.getType(), name, resolve(zext.getValue(), substitution));
    }

    /** 可安全复制的纯计算。有副作用或会重复访存的指令一律不在此列。 */
    private static boolean isDuplicable(IrInstruction instr) {
        return instr instanceof CmpInst || instr instanceof BinaryOperator
                || instr instanceof ZextInst;
    }

    private static boolean usedOnlyIn(IrInstruction instr, IrBlock block) {
        for (Use use : instr.getUses()) {
            if (!(use.getUser() instanceof IrInstruction user) || user.getBlock() != block) {
                return false;
            }
        }
        return true;
    }

    private static void replaceTerminator(IrBlock block, IrInstruction terminator) {
        block.getLast().removeFromBlock();
        block.addInstr(terminator);
    }
}