package midend.symbol;

import midend.llvm.IrValue;
import midend.llvm.frame.IrFunction;
import midend.llvm.global.IrGlobalValue;

import java.util.ArrayList;
import java.util.HashMap;

public class SymbolTable {
    private SymbolTable father = null;
    private final ArrayList<SymbolTable> sons = new ArrayList<>();
    private final HashMap<String, Symbol> symbols = new HashMap<>();

    public SymbolTable(SymbolTable father) {
        this.father = father;
        if (father != null) {
            father.addSon(this);
        }
    }

    public Symbol query(String ident) {
        if (symbols.containsKey(ident)) {
            return symbols.get(ident);
        } else if (father != null){
            return father.query(ident);
        } else {
            return null;
        }
    }

    private void put(String ident, Symbol symbol) {
        if (!symbols.containsKey(ident)) {
            symbols.put(ident, symbol);
        } else {
            throw new RuntimeException("Symbol " + ident + " has existed!!!!");
        }

    }

    public void add(Symbol symbol) {
        put(symbol.getIdent(), symbol);
        if (symbol.isGlobal()) {
            SymbolManager.addIrGlobalValue((IrGlobalValue) symbol.getAddress());
        } else if (symbol.isFunction()) {
            SymbolManager.addFunctions((IrFunction) symbol.getAddress());
        } else {
            throw new RuntimeException("Unknown Symbol Type!!!");
        }
    }

    public void addSon(SymbolTable symbolTable) {
        sons.add(symbolTable);
    }

    public ArrayList<SymbolTable> getSons() {
        return sons;
    }

    public SymbolTable getFather() {
        return father;
    }
}