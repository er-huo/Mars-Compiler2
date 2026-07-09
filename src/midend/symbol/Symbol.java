package midend.symbol;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.instr.IrInstruction;

public class Symbol {
    private String name;
    private IrValue irValue;
    private IrConstant value;

    public Symbol(String name, IrConstant value) {
        this.name = name;
        this.value = value;
    }

    public void setIrValue(IrValue irValue) {
        this.irValue = irValue;
    }

    public String getName() {
        return name;
    }
}