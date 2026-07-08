package midend.llvm.global;

import midend.llvm.IrValue;
import midend.symbol.Symbol;

public class IrGlobalVariable extends IrGlobalValue {
    private Symbol symbol;

    public IrGlobalVariable(Symbol symbol) {
        super(symbol.getIrType());
        this.symbol = symbol;
    }

    @Override
    public String getIrName() {
        String ident = symbol.getIdent();
        StringBuilder sb = new StringBuilder();
        sb.append("@").append(symbol.getIdent());
        if (isStatic()) {
            //todo
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getIrName()).append(" = ");
        if (isStatic()) {
            sb.append("internal");
        } else {
            sb.append("dso_local");
        }
        sb.append(" global ");

        sb.append(getInitValue());
        return sb.toString();
    }

    private boolean isStatic() {
        return symbol.isStatic();
    }

    private boolean isConst() {
        return symbol.isConstant();
    }

    private IrValue getInitValue() {
        return symbol.getInitValue();
    }
}
