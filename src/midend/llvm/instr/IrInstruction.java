package midend.llvm.instr;

import midend.llvm.IrValue;
import midend.llvm.type.IrType;

public class IrInstruction extends IrValue {
    public IrInstruction(IrType type) {
        super(type, "instruction");
    }
}
