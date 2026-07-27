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

    public void setOperand(int index, IrValue newValue) {
        Use use = operands.get(index);
        IrValue old = use.getValue();
        if (old == newValue) {
            return;
        }
        if (old != null) {
            old.removeUse(use);
        }
        use.setValue(newValue);
        if (newValue != null) {
            newValue.addUse(use);
        }
    }

    public void replaceOperand(IrValue oldValue, IrValue newValue) {
        for (int i = 0; i < operands.size(); i++) {
            if (operands.get(i).getValue() == oldValue) {
                setOperand(i, newValue);
            }
        }
    }

    public void dropAllOperands() {
        for (Use use : operands) {
            IrValue value = use.getValue();
            if (value != null) {
                value.removeUse(use);
            }
        }
        operands.clear();
    }

    protected void removeOperandAt(int index) {
        Use use = operands.remove(index);
        IrValue value = use.getValue();
        if (value != null) {
            value.removeUse(use);
        }
    }
}