package midend.llvm.instr.memory;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.derived.IrPointerType;

public class LoadInst extends IrInstruction {
    private IrValue pointer;

    public LoadInst(String name, IrValue pointer) {
        super(((IrPointerType) pointer.getType()).getReferenceType(), name);
        this.pointer = pointer;
    }

    public IrValue getPointer() {
        return pointer;
    }

    @Override
    public String toString() {
        return name + " = load " + type + ", " + pointer.getType() + " " + pointer.getName();
    }
}
