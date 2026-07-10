package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

public class IrBlock extends IrValue {
    public IrBlock(String name) {
        super(IrTypeFactory.getVoidType(), name);
    }
}
