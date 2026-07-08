package midend.llvm.instr;

import midend.IrUser;
import midend.llvm.type.IrType;
import midend.visitor.BlockVisitor;

public class IrInstruction extends IrUser {
    private static boolean autoAdd = true;

    public IrInstruction(IrType irType) {
        super(irType);
        if (autoAdd) {
            BlockVisitor.getCurBlock().addInstr(this);
        }
    }

    public static void setAutoAdd(boolean a) {
        autoAdd = a;
    }
}
