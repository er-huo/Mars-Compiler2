package midend.llvm.frame;

import midend.llvm.global.IrGlobalValue;
import midend.llvm.global.IrGlobalString;

import java.util.ArrayList;

public class IrModule {
    private ArrayList<IrGlobalValue> globalValues = new ArrayList<>();
    private ArrayList<IrGlobalString> globalStrings = new ArrayList<>();
    private ArrayList<IrFunction> functions = new ArrayList<>();

    public void addGlobalValue(IrGlobalValue globalValue) {
        globalValues.add(globalValue);
    }

    public void addGlobalString(IrGlobalString globalString) {
        globalStrings.add(globalString);
    }

    public void addFunction(IrFunction function) {
        functions.add(function);
    }

    public ArrayList<IrFunction> getFunctions() {
        return functions;
    }

    public ArrayList<IrGlobalValue> getGlobalValues() {
        return globalValues;
    }

    public ArrayList<IrGlobalString> getGlobalStrings() {
        return globalStrings;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (IrGlobalString globalString: globalStrings) {
            sb.append(globalString).append('\n');
        }
        for (IrGlobalValue globalValue: globalValues) {
            sb.append(globalValue).append('\n');
        }
        sb.append('\n');
        for (IrFunction function: functions) {
            sb.append(function).append('\n');
        }
        return sb.toString();
    }
}
