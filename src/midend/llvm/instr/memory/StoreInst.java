package midend.llvm.instr.memory;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class StoreInst extends IrInstruction {
    private IrValue value;
    private IrValue addr;

    public StoreInst(IrValue addr, IrValue value) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        this.addr = addr;
        this.value = value;
    }

    public IrValue getAddr() {
        return addr;
    }

    public IrValue getValue() {
        return value;
    }

    @Override
    public String toString() {
        return "store " + value.getType() + " " + value.getName() + ", " + addr.getType() + " " + addr.getName();
    }
}
