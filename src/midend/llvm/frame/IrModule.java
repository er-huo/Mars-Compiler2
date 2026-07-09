package midend.llvm.frame;

import midend.llvm.global.IrGlobalValue;

import java.util.ArrayList;

public class IrModule {
    private ArrayList<IrGlobalValue> globalValues = new ArrayList<>();

    public void addGlobalValue(IrGlobalValue globalValue) {
        globalValues.add(globalValue);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (IrGlobalValue globalValue: globalValues) {
            sb.append(globalValue).append('\n');
        }
        return sb.toString();
    }
}
