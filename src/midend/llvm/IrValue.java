package midend.llvm;

import midend.llvm.type.IrType;

public class IrValue {
    private String name = "unknown";
    private IrType type;

    public IrValue(IrType irType) {
        this.type = irType;
    }

    public String getIrName() {
        return name;
    }

    public IrType getIrType() {
        return type;
    }

    public void setIrType(IrType irType) {
        this.type = irType;
    }
}
