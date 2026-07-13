package midend.llvm.instr.branch;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

public class RetInst extends IrInstruction {
    private IrValue value;

    public RetInst(IrValue value) {
        super(IrTypeFactory.getVoidType(), "anonymous");
        this.value = value;
    }

    public IrValue getValue() {
        return value;
    }

    @Override
    public String toString() {
        return "ret " + (value == null ? "void" : value.getType() + " " + value.getName());
    }
}
