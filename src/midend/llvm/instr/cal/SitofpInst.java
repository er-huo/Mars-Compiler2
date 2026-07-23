package midend.llvm.instr.cal;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class SitofpInst extends IrInstruction {
    public SitofpInst(IrType type, String name, IrValue value) {
        super(type, name);
        addOperand(value);
    }

    public IrValue getValue() {
        return getOperand(0);
    }

    @Override
    public String toString() {
        return name + " = sitofp " + getValue().getType() + " " + getValue().getName() + " to " + type;
    }
}
