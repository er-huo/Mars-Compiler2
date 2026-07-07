package midend;

import midend.llvm.IrValue;

import java.util.ArrayList;
import java.util.List;

public class IrUser extends IrValue {
    private List<IrValue> usees = new ArrayList<>();

    public IrUser() {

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
