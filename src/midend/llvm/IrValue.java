package midend.llvm;

import midend.llvm.type.IrType;

public class IrValue {

    protected IrType type;
    protected String name;

    public IrValue(IrType type, String name) {
        this.type = type;
        this.name = name;
    }

    public IrType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setType(IrType type) {
        this.type = type;
    }
}
