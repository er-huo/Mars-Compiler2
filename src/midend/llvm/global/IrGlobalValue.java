package midend.llvm.global;

import midend.llvm.IrValue;
import midend.llvm.frame.IrModule;
import midend.llvm.type.IrType;
import midend.symbol.SymbolManager;

public class IrGlobalValue extends IrValue {
    public IrGlobalValue(IrType irType) {
        super(irType);
    }
}
