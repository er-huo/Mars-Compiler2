package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.Use;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.other.PhiInst;
import pass.tpass.TransformPass;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class PhiSimplify extends TransformPass {
    public PhiSimplify(IrModule module) {
        super(module);
    }

    @Override
    public boolean transform() {
        boolean changed = false;
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            changed |= simplifyFunction(function);
        }
        return changed;
    }

    private boolean simplifyFunction(IrFunction function) {
        Deque<PhiInst> worklist = new ArrayDeque<>();
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof PhiInst phi) {
                    worklist.addLast(phi);
                }
            }
        }

        boolean changed = false;
        while (!worklist.isEmpty()) {
            PhiInst phi = worklist.removeFirst();
            if (phi.getBlock() == null) {
                continue;
            }
            IrValue replacement = trivialValue(phi);
            if (replacement == null) {
                continue;
            }
            for (PhiInst user : phiUsers(phi)) {
                if (user != phi) {
                    worklist.addLast(user);
                }
            }
            phi.replaceAllUsesWith(replacement);
            phi.removeFromBlock();
            changed = true;
        }
        return changed;
    }

    private IrValue trivialValue(PhiInst phi) {
        IrValue only = null;
        for (int i = 0; i < phi.getIncomingCount(); i++) {
            IrValue value = phi.getIncomingValue(i);
            if (value == phi || value == only) {
                continue;
            }
            if (only != null) {
                return null;
            }
            only = value;
        }
        return only;
    }

    private List<PhiInst> phiUsers(PhiInst phi) {
        List<PhiInst> users = new ArrayList<>();
        for (Use use : phi.getUses()) {
            if (use.getUser() instanceof PhiInst user) {
                users.add(user);
            }
        }
        return users;
    }
}
