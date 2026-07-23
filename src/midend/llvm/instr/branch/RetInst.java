package midend.llvm.instr.branch;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class RetInst extends IrInstruction {
    public RetInst(IrValue value) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        if (value != null) {
            addOperand(value);
        }
    }

    public IrValue getValue() {
        return getOperandCount() == 0 ? null : getOperand(0);
    }

    @Override
    public String toString() {
        IrValue value = getValue();
        return "ret " + (value == null ? "void" : value.getType() + " " + value.getName());
    }
}
