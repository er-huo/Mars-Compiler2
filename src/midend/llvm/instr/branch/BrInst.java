package midend.llvm.instr.branch;

import midend.llvm.IrValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class BrInst extends IrInstruction {
    public BrInst(IrValue cond, IrBlock trueBlock, IrBlock falseBlock) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        addOperand(cond);
        addOperand(trueBlock);
        addOperand(falseBlock);
    }

    public IrValue getCond() {
        return getOperand(0);
    }

    public IrBlock getTrueBlock() {
        return (IrBlock) getOperand(1);
    }

    public IrBlock getFalseBlock() {
        return (IrBlock) getOperand(2);
    }

    public String toString() {
        return "br i1 " + getCond().getName() +
                ", label %" + getTrueBlock().getName() + ", label %" + getFalseBlock().getName();
    }

}
