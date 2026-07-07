package midend.symbol;

public class SymbolManager {
    private static int dep = 0;

    public boolean isGlobal() {
        return dep == 0;
    }
}
