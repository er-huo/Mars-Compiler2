package midend.symbol;

import midend.llvm.IrValue;

import java.util.HashMap;

public class SymbolTable {
    private SymbolTable father;
    private HashMap<String, Symbol> map = new HashMap<>();

    public SymbolTable(SymbolTable father) {
        this.father = father;
    }
}