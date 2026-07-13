package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

import java.util.ArrayList;

public class IrBlock extends IrValue {
    private ArrayList<IrInstruction> instructions = new ArrayList<>();

    public IrBlock(String name) {
        super(IrTypeFactory.getVoidType(), name);
    }

    public void addInstr(IrInstruction instruction) {
        instructions.add(instruction);
    }

    public ArrayList<IrInstruction> getInstructions() {
        return instructions;
    }

    public void fixLastStmtIsReturn(IrType type) {
        if (instructions.isEmpty() || !(instructions.getLast() instanceof RetInst)) {
            instructions.add(new RetInst(type.zero()));
        }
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
