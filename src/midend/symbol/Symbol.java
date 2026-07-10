package midend.symbol;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;

public class Symbol {
    private String name;
    private IrValue irValue;
    private IrConstant value;

    public Symbol(String name, IrConstant value) {
        this.name = name;
        this.value = value;
    }

    public Symbol(String name) {
        this.name = name;
        this.value = null;
    }

    public void setIrValue(IrValue irValue) {
        this.irValue = irValue;
    }

    public String getName() {
        return name;
    }

    public IrConstant getValue() {
        return value;
    }

    public IrValue getIrValue() {
        return irValue;
    }
}