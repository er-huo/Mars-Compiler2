package midend.llvm.instr.memory;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class StoreInst extends IrInstruction {
    public StoreInst(IrValue addr, IrValue value) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        addOperand(value);
        addOperand(addr);
    }

    public IrValue getAddr() {
        return getOperand(1);
    }

    public IrValue getValue() {
        return getOperand(0);
    }

    @Override
    public String toString() {
        return "store " + getValue().getType() + " " + getValue().getName() + ", "
                + getAddr().getType() + " " + getAddr().getName();
    }
}
