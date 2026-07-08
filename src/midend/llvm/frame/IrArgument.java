package midend.llvm.frame;

import midend.IrUser;
import midend.llvm.IrValue;
import midend.llvm.type.IrType;
import midend.symbol.Symbol;

import java.util.ArrayList;

public class IrArgument extends IrValue{
    private Symbol symbol;
    private IrFunction function;

    public IrArgument(Symbol symbol) {
        super(symbol.getIrType());

    }

    public void setFunction(IrFunction irFunction) {
        this.function = irFunction;
    }

    public IrFunction getFunction() {
        return function;
    }
}
