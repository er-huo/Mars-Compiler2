package pass.transform.algebra;

import midend.llvm.IrValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import pass.tpass.TransformPass;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class AlgebraicSimplify extends TransformPass {

    public AlgebraicSimplify(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            for (IrBlock block : function.getBlocks()) {
                for (IrInstruction root : new ArrayList<>(block.getInstructions())) {
                    changed |= tryRewrite(root);
                }
            }
        }
        return changed;
    }

    private static boolean tryRewrite(IrInstruction instruction) {
        if (instruction.getBlock() == null || !isRoot(instruction)) {
            return false;
        }
        Set<IrInstruction> consumed = new LinkedHashSet<>();
        Polynomial polynomial = Polynomial.of(instruction, consumed, true);
        if (polynomial == null || consumed.size() <= 1 || polynomial.cost() >= consumed.size()) {
            return false;
        }

        IrValue replacement = polynomial.rebuild(instruction);
        if (replacement == instruction) {
            return false;
        }
        instruction.replaceAllUsesWith(replacement);
        instruction.removeFromBlock();
        discardDeadInputs(consumed);
        return true;
    }

    /**
     * 是不是一棵表达式树的根。
     *
     * <p>「使用者里还有同类算术」就不是根——那条使用者会把本条一起拍平，
     * 在这里重建只会打断它。
     */
    private static boolean isRoot(IrInstruction instruction) {
        if (!(instruction instanceof BinaryOperator binary) || !flattenable(binary)) {
            return false;
        }
        if (binary.getUses().size() != 1) {
            return true;        // 多个使用者（或没有）：没人会替它拍平，只能自己当根
        }
        return !(binary.getUses().getFirst().getUser() instanceof BinaryOperator user
                && flattenable(user));
    }

    private static boolean flattenable(BinaryOperator binary) {
        if (!binary.getType().isInt()) {
            return false;
        }
        BinaryOperator.OpType op = binary.getOpType();
        return op == BinaryOperator.OpType.ADD || op == BinaryOperator.OpType.SUB
                || op == BinaryOperator.OpType.MUL || op == BinaryOperator.OpType.SDIV;
    }

    /**
     * 拆开的中间指令现在没人用了，就地删掉。
     *
     * <p>不删也不算错（`DeadCodeElimination` 在流水线末尾会收拾），
     * 但留着会让紧随其后的 GVN 对着一堆死指令做无用功。
     * 逆序删：靠后的指令用着靠前的，先删后者才能让前者的使用者归零。
     */
    private static void discardDeadInputs(Set<IrInstruction> consumed) {
        List<IrInstruction> ordered = new ArrayList<>(consumed);
        for (int i = ordered.size() - 1; i >= 0; i--) {
            IrInstruction instruction = ordered.get(i);
            if (instruction.getBlock() != null && instruction.getUses().isEmpty()) {
                instruction.removeFromBlock();
            }
        }
    }
}