package midend.llvm.instr;

import midend.llvm.IrValue;
import midend.llvm.type.IrType;

public class IrInstruction extends IrValue {

    public IrInstruction(IrType type, String name) {
        super(type, name);
    }
}
