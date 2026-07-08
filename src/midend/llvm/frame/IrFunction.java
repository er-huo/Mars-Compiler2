package midend.llvm.frame;

import midend.IrUser;
import midend.llvm.IrValue;
import midend.llvm.type.IrType;
import midend.symbol.Symbol;

import java.util.List;

public class IrFunction extends IrUser {
    private List<IrArgument> irArguments; // Argument不计入被IrFunction use的行列中
    private Symbol symbol;

    public IrFunction(Symbol symbol) {
        super(symbol.getIrType()); // todo
        addUsee(new IrBlock());
    }

    public void addArgument(IrArgument irArgument) {
        irArguments.add(irArgument);
    }

    public List<IrArgument> getIrArguments() {
        return irArguments;
    }

    public IrType getReturnType() {
        return getIrType();
    }

    public IrBlock getBlock() {
        return (IrBlock) getUsee(0);
    }

    public Symbol getSymbol() {
        return symbol;
    }

    @Override
    public void addUsee(IrValue value) {
        getBlock().addUsee(value);
    }


}
