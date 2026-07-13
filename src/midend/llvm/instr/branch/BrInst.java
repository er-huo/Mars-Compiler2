package midend.llvm.instr.branch;

import midend.llvm.IrValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class BrInst extends IrInstruction {
    private IrValue cond;
    private IrBlock trueBlock;
    private IrBlock falseBlock;

    public BrInst(IrValue cond, IrBlock trueBlock, IrBlock falseBlock) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        this.cond = cond;
        this.trueBlock = trueBlock;
        this.falseBlock = falseBlock;
    }

    public IrValue getCond() {
        return cond;
    }

    public IrBlock getTrueBlock() {
        return trueBlock;
    }

    public IrBlock getFalseBlock() {
        return falseBlock;
    }

    public String toString() {
        return "br i1 " + cond.getName() +
                ", label %" + trueBlock.getName() + ", label %" + falseBlock.getName();
    }

}
