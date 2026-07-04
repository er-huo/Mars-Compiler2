package frontend.ir.symbol;

import frontend.ir.type.Type;
import frontend.ir.value.Value;

public abstract class Symbol {
    private Type type;
    private Value value;
    private String ident;
    private Value initValue;

    protected Symbol() {
    }

    protected Symbol(String ident, Type type) {
        this(ident, type, null, null);
    }

    protected Symbol(String ident, Type type, Value value, Value initValue) {
        this.ident = ident;
        this.type = type;
        this.value = value;
        this.initValue = initValue;
    }

    public String getIdent() {
        return ident;
    }

    public void setIdent(String ident) {
        this.ident = ident;
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public Value getValue() {
        return value;
    }

    public void setValue(Value value) {
        this.value = value;
    }

    public Value getInitValue() {
        return initValue;
    }

    public void setInitValue(Value initValue) {
        this.initValue = initValue;
    }

    public boolean hasInitValue() {
        return initValue != null;
    }

    public boolean isConst() {
        return type != null && type.isConst();
    }
}
