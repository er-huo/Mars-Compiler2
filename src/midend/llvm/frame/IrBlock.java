package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrTypeFactory;

import java.util.ArrayList;

public class IrBlock extends IrValue {
    ArrayList<IrInstruction> instructions = new ArrayList<>();

    public IrBlock(String name) {
        super(IrTypeFactory.getVoidType(), name);
    }

    public void addInstr(IrInstruction instruction) {
        instructions.add(instruction);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(":\n");
        for (IrInstruction instruction: instructions) {
            sb.append('\t').append(instruction).append('\n');
        }
        return sb.toString();
    }
}
