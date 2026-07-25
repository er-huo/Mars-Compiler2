package midend.llvm;

import midend.llvm.type.IrType;

import java.util.ArrayList;

public class IrValue {

    protected IrType type;
    protected String name;

    private final ArrayList<Use> uses = new ArrayList<>();

    public IrValue(IrType type, String name) {
        this.type = type;
        this.name = name;
    }

    public void setType(IrType type) {
        this.type = type;
    }

    public IrType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public void addUse(Use use) {
        uses.add(use);
    }

    public void removeUse(Use use) {
        uses.remove(use);
    }

    public ArrayList<Use> getUses() {
        return uses;
    }

    public void replaceAllUsesWith(IrValue newValue) {
        if (newValue == this) {
            return;
        }
        for (Use use : uses) {
            use.setValue(newValue);
            newValue.addUse(use);
        }
        uses.clear();
    }
}