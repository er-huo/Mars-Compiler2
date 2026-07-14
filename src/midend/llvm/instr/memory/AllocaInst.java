package midend.llvm.instr.memory;

import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

public class AllocaInst extends IrInstruction {
    private IrType allocateType;

    public AllocaInst(IrType type, String name) {
        super(IrTypeFactory.getPointerType(type), name);
        allocateType = type;
    }

    public IrType getAllocateType() {
        return allocateType;
    }

    public String toString() {
        return name + " = alloca " + allocateType;
    }
}
