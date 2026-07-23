package midend.llvm;

import midend.llvm.type.IrType;

import java.util.ArrayList;

public abstract class User extends IrValue {

    private final ArrayList<Use> operands = new ArrayList<>();

    public User(IrType type, String name) {
        super(type, name);
    }

    protected void addOperand(IrValue value) {
        Use use = new Use(this, value);
        operands.add(use);
        if (value != null) {
            value.addUse(use);
        }
    }

    public IrValue getOperand(int index) {
        return operands.get(index).getValue();
    }

    public int getOperandCount() {
        return operands.size();
    }
}