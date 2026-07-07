package midend.llvm.frame;

import midend.symbol.SymbolTable;

import java.util.ArrayList;
import java.util.List;

public class IrModule {
    private final List<IrFunction> functions = new ArrayList<>();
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

}
