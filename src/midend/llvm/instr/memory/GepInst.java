package midend.llvm.instr.memory;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;

import java.util.ArrayList;

public class GepInst extends IrInstruction {

    private boolean hasLeadingZero;

    public GepInst(String name, IrValue pointer, ArrayList<IrValue> index, boolean hasLeadingZero) {
        super(IrTypeFactory.getVoidType(), name);
        addOperand(pointer);
        for (IrValue idx : index) {
            addOperand(idx);
        }
        this.hasLeadingZero = hasLeadingZero;
        setType(computeType());
    }

    private IrType computeType() {
        IrPointerType pointer = (IrPointerType) getPointer().getType();
        int start = hasLeadingZero ? 0 : 1;
        for (int i = start; i < getIndex().size(); i++) {
            IrArrayType referenceType = (IrArrayType) pointer.getReferenceType();
            pointer = IrTypeFactory.getPointerType(referenceType.getElementType());
        }
        return pointer;
    }

    public IrValue getPointer() {
        return getOperand(0);
    }

    public ArrayList<IrValue> getIndex() {
        ArrayList<IrValue> index = new ArrayList<>();
        for (int i = 1; i < getOperandCount(); i++) {
            index.add(getOperand(i));
        }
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

        IrPointerType ptrType = (IrPointerType) getPointer().getType();
        IrType sourceType = ptrType.getReferenceType();
        sb.append(sourceType).append(", ");
        sb.append(ptrType).append(" ").append(getPointer().getName());

        if (hasLeadingZero) {
            sb.append(", i32 0");
        }

        for (IrValue idx : getIndex()) {
            sb.append(", ").append(idx.getType()).append(" ").append(idx.getName());
        }

        return sb.toString();
    }
}

