package midend.symbol;

import midend.llvm.IrValue;

public class Symbol {
    private IrValue address;
    private IrValue initValue;
    private String ident;

    private boolean isGlobal = false;
    private boolean isStatic = false;
    private boolean isConstant = false;

    public Symbol(String ident) {
        this.ident = ident;
    }

    public IrValue getAddress() {
        return address;
    }

    public IrValue getInitValue() {
        return initValue;
    }

    public String getIdent() {
        return ident;
    }

    public boolean isGlobal() {
        return isGlobal;
    }

    public boolean isStatic() {
        return isStatic;
    }

    public boolean isConstant() {
        return isConstant;
    }

    public void setAddress(IrValue address) {
        this.address = address;
    }

    public void setInitValue(IrValue initValue) {
        this.initValue = initValue;
    }

    public void setIdent(String ident) {
        this.ident = ident;
    }

    public void setGlobal(boolean global) {
        isGlobal = global;
    }

    public void setStatic(boolean aStatic) {
        isStatic = aStatic;
    }

    public void setConstant(boolean constant) {
        isConstant = constant;
    }
}