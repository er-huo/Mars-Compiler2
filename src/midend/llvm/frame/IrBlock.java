package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

import java.util.ArrayList;

public class IrBlock extends IrValue {
    private final ArrayList<IrInstruction> instructions = new ArrayList<>();

    public IrBlock(String name) {
        super(IrTypeFactory.getVoidType(), name);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getName()).append(":\n");
        for (IrInstruction instruction : instructions) {
            sb.append("  ").append(instruction).append("\n");
        }
        return sb.toString();
    }
}
