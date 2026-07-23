package midend.llvm.instr.cal;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class FptosiInst extends IrInstruction {
    public FptosiInst(IrType type, String name, IrValue value) {
        super(type, name);
        addOperand(value);
    }

    public IrValue getValue() {
        return getOperand(0);
    }

    @Override
    public String toString() {
        return name + " = fptosi " + getValue().getType() + " " + getValue().getName() + " to " + type;
    }
}
