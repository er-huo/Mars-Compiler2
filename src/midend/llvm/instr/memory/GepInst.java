package midend.llvm.instr.memory;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;

import java.util.ArrayList;

public class GepInst extends IrInstruction {

    private ArrayList<IrValue> index;
    private IrValue pointer;
    private boolean hasLeadingZero;

    public GepInst(String name, IrValue pointer, ArrayList<IrValue> index, boolean hasLeadingZero) {
        super(IrTypeFactory.getVoidType(), name);
        this.pointer = pointer;
        this.index = index;
        this.hasLeadingZero = hasLeadingZero;
        setType(computeType());
    }

    private IrType computeType() {
        IrPointerType pointer = (IrPointerType) this.pointer.getType();
        int start = hasLeadingZero ? 0 : 1;
        for (int i = start; i < index.size(); i++) {
            IrArrayType referenceType = (IrArrayType) pointer.getReferenceType();
            pointer = IrTypeFactory.getPointerType(referenceType.getElementType());
        }
        return pointer;
    }

    public IrValue getPointer() {
        return pointer;
    }

    public ArrayList<IrValue> getIndex() {
        return index;
    }

    public boolean hasLeadingZero() {
        return hasLeadingZero;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(" = ");
        sb.append("getelementptr inbounds ");

        IrPointerType ptrType = (IrPointerType) pointer.getType();
        IrType sourceType = ptrType.getReferenceType();
        sb.append(sourceType).append(", ");
        sb.append(ptrType).append(" ").append(pointer.getName());

        if (hasLeadingZero) {
            sb.append(", i32 0");
        }

        for (IrValue idx : index) {
            sb.append(", ").append(idx.getType()).append(" ").append(idx.getName());
        }

        return sb.toString();
    }
}

