package midend;

import midend.llvm.IrValue;
import midend.llvm.type.IrType;

import java.util.ArrayList;
import java.util.List;

public class IrUser extends IrValue {
    private List<IrValue> usees = new ArrayList<>();

    public IrUser(IrType irType) {
        super(irType);
    }

    public void addUsee(IrValue value) {
        usees.add(value);
    }

    public List<IrValue> getUsees() {
        return usees;
    }

    public IrValue getUsee(int index) {
        return usees.get(index);
    }
}
