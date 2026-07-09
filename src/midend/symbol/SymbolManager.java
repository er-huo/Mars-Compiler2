package midend.symbol;

public class SymbolManager {
    private static int dep = 0;
    private static SymbolTable curSymbolTable = new SymbolTable(null);

    public static boolean isGlobal() {
        return dep == 0;
    }

    public static void addSymbol(Symbol symbol) {
        curSymbolTable.addSymbol(symbol);
    }

    public static Symbol getSymbol(String name) {
        SymbolTable table = curSymbolTable;
        while (table != null) {
            Symbol symbol = table.getSymbol(name);
            if (symbol != null) {
                return symbol;
            }
            table = table.getFather();
        }
        return null;
    }

    public static void stepIntoChildTable() {
        curSymbolTable = new SymbolTable(curSymbolTable);
        dep++;
    }

    public static void backToFather() {
        curSymbolTable = curSymbolTable.getFather();
        dep--;
    }
}
