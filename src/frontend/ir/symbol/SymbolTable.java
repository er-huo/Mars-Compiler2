package frontend.ir.symbol;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class SymbolTable {
    private final SymbolTable father;
    private final ArrayList<SymbolTable> sons = new ArrayList<>();
    private final HashMap<String, Symbol> symbols = new HashMap<>();

    public SymbolTable() {
        this(null);
    }

    public SymbolTable(SymbolTable father) {
        this.father = father;
        if (father != null) {
            father.addSon(this);
        }
    }

    public void addSon(SymbolTable son) {
        if (son != null) {
            sons.add(son);
        }
    }

    public ArrayList<SymbolTable> getSons() {
        return sons;
    }

    public SymbolTable getFather() {
        return father;
    }

    public Symbol query(String ident) {
        Symbol symbol = queryCurrent(ident);
        if (symbol != null) {
            return symbol;
        }
        if (father != null) {
            return father.query(ident);
        }
        return null;
    }

    public Symbol queryCurrent(String ident) {
        return symbols.get(ident);
    }

    public boolean containsInCurrent(String ident) {
        return symbols.containsKey(ident);
    }

    public boolean addSymbol(Symbol symbol) {
        if (symbol == null) {
            return false;
        }
        String ident = symbol.getIdent();
        if (ident == null || containsInCurrent(ident)) {
            return false;
        }
        symbols.put(ident, symbol);
        return true;
    }

    public Map<String, Symbol> getSymbols() {
        return Collections.unmodifiableMap(symbols);
    }
}
