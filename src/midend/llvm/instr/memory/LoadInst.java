package midend.llvm.instr.memory;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.derived.IrPointerType;

public class LoadInst extends IrInstruction {
    public LoadInst(String name, IrValue pointer) {
        super(((IrPointerType) pointer.getType()).getReferenceType(), name);
        addOperand(pointer);
    }

    public IrValue getPointer() {
        return getOperand(0);
    }

    @Override
    public String toString() {
        return name + " = load " + type + ", " + getPointer().getType() + " " + getPointer().getName();
    }
}
