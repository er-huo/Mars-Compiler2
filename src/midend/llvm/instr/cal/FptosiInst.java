package midend.llvm.instr.cal;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class FptosiInst extends IrInstruction {
    private IrValue value;

    public FptosiInst(IrType type, String name, IrValue value) {
        super(type, name);
        this.value = value;
    }

    public IrValue getValue() {
        return value;
    }

    @Override
    public String toString() {
        return name + " = fptosi " + value.getType() + " " + value.getName() + " to " + type;
    }
}
