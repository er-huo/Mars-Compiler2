package midend.llvm.frame;

import midend.llvm.global.IrGlobalValue;
import midend.symbol.SymbolTable;

import java.util.ArrayList;
import java.util.List;

public class IrModule {
    private final List<IrFunction> functions = new ArrayList<>();
    private final List<IrGlobalValue> globalValues = new ArrayList<>();
    private final SymbolTable globalTable = new SymbolTable(null);

    public IrModule() {

    }

    public void addFunction(IrFunction irFunction) {
        functions.add(irFunction);
    }

    public List<IrFunction> getFunctions() {
        return functions;
    }

    public SymbolTable getGlobalTable() {
        return globalTable;
    }

    public void addGlobalValue(IrGlobalValue globalValue) {
        globalValues.add(globalValue);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (IrGlobalValue irGlobalVariable : globalValues) {
            sb.append(irGlobalVariable).append("\n");
        }
        sb.append('\n');
        for (IrFunction irFunction : functions) {
//            if (!(irFunction instanceof IrGlobalFunc)) { todo
                sb.append(irFunction).append("\n");
//            }
        }
        return sb.toString();
    }

}
