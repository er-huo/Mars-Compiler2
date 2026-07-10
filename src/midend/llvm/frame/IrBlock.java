package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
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
}
