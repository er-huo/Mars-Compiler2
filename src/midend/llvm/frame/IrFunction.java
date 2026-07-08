package midend.llvm.frame;

import midend.IrUser;
import midend.llvm.IrValue;
import midend.llvm.type.IrType;

import java.util.List;

public class IrFunction extends IrUser {
    private IrType returnType;
    private List<IrArgument> irArguments; // Argument不计入被IrFunction use的行列中

    public IrFunction(IrType irType) {
        super(irType);
        this.returnType = irType; // todo
    }

    public void addArgument(IrArgument irArgument) {
        irArguments.add(irArgument);
        addUsee(new IrBlock());
    }

    public List<IrArgument> getIrArguments() {
        return irArguments;
    }

    public IrType getReturnType() {
        return returnType;
    }

    public IrBlock getBlock() {
        return (IrBlock) getUsee(0);
    }

    @Override
    public void addUsee(IrValue value) {
        getBlock().addUsee(value);
    }


}
