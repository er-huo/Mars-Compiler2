package midend.symbol;

import java.util.HashMap;

public class SymbolTable {
    private SymbolTable father;
    private HashMap<String, Symbol> map = new HashMap<>();

    public SymbolTable(SymbolTable father) {
        this.father = father;
    }

    public void addSymbol(Symbol symbol) {
        map.put(symbol.getName(), symbol);
    }

    public Symbol getSymbol(String name) {
        if (map.containsKey(name)) {
            return map.get(name);
        }
        return null;
    }

    public SymbolTable getFather() {
        return father;
    }
}