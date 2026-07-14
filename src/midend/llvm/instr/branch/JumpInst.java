package midend.llvm.instr.branch;

import midend.llvm.frame.IrBlock;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class JumpInst extends IrInstruction {
    private IrBlock block;

    public JumpInst(IrBlock block) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        this.block = block;
    }

    public IrBlock getBlock() {
        return block;
    }

    @Override
    public String toString() {
        return "br label %" + block.getName();
    }
}
