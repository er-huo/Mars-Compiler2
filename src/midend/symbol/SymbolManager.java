package midend.symbol;

import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;

public class SymbolManager {
    private static IrModule irModule;
    private static SymbolTable globalSymbolTable;
    private static SymbolTable curSymbolTable;
    private static int dep = 0;

    public static SymbolTable getCurSymbolTable() {
        return curSymbolTable;
    }

    public static SymbolTable getGlobalSymbolTable() {
        return globalSymbolTable;
    }

    public static void setIrModule(IrModule module) {
        irModule = module;
    }

    public static IrModule getIrModule() {
        return irModule;
    }

    public static void setCurSymbolTable(SymbolTable symbolTable) {
        curSymbolTable = symbolTable;
    }

    public static void setGlobalSymbolTable(SymbolTable symbolTable) {
        globalSymbolTable = getCurSymbolTable();
    }

    public static void addSymbol(Symbol symbol) {
        curSymbolTable.add(symbol);
    }

    public boolean isGlobal() {
        return dep == 0;
    }

    public static void generateSymbolTable() {
        SymbolTable symbolTable = new SymbolTable(getCurSymbolTable());
        setCurSymbolTable(symbolTable);
    }

    public static void backToFather() {
        setCurSymbolTable(getCurSymbolTable().getFather());
    }

    public static void addFunctions(IrFunction function) {
        getIrModule().addFunction(function);
    }

    public static void addIrGlobalValue(IrGlobalValue irGlobalValue) {
        getIrModule().addGlobalValue(irGlobalValue);
    }
}
