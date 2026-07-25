package midend.llvm.instr.branch;

import midend.llvm.frame.IrBlock;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class JumpInst extends IrInstruction {
    public JumpInst(IrBlock block) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        addOperand(block);
    }

    public IrBlock getTargetBlock() {
        return (IrBlock) getOperand(0);
    }

    @Override
    public String toString() {
        return "br label %" + getTargetBlock().getName();
    }
}
