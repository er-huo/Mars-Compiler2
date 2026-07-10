package midend.llvm.instr.cal;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

public class SitofpInst extends IrInstruction {

    private final IrValue value;
    private final IrType targetType;

    public SitofpInst(IrValue value, IrType targetType) {
        super(targetType);
        this.value = value;
        this.targetType = targetType;
    }

    @Override
    public String toString() {
        return String.format("%s = sitofp %s %s to %s",
                getName(), value.getType(), value.getName(), targetType);
    }

    public IrValue getValue() { return value; }

    public IrType getTargetType() { return targetType; }
}