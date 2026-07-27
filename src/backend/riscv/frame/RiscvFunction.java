package backend.riscv.frame;

import backend.riscv.FloatRegister;
import backend.riscv.Register;
import backend.riscv.VirtReg;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class RiscvFunction {

    private final String name;
    private final List<RiscvBlock> blocks = new ArrayList<>();
    private final StackFrame frame = new StackFrame();

    private int virtRegCounter = 0;

    private final Set<Register> usedCalleeSavedInt = new LinkedHashSet<>();
    private final Set<FloatRegister> usedCalleeSavedFloat = new LinkedHashSet<>();

    private final String epilogueLabel;

    public RiscvFunction(String name) {
        this.name = name;
        this.epilogueLabel = name + "_epilogue";
    }

    public String getName() {
        return name;
    }

    public String getEpilogueLabel() {
        return epilogueLabel;
    }

    public List<RiscvBlock> getBlocks() {
        return blocks;
    }

    public RiscvBlock getEntryBlock() {
        return blocks.getFirst();
    }

    public RiscvBlock createBlock(String label) {
        RiscvBlock block = new RiscvBlock(label, this);
        blocks.add(block);
        return block;
    }

    public void addBlock(RiscvBlock block) {
        blocks.add(block);
    }

    public StackFrame getFrame() {
        return frame;
    }

    public VirtReg newVirtReg(VirtReg.Width width) {
        return new VirtReg(virtRegCounter++, width);
    }

    public VirtReg newIntVirtReg() {
        return newVirtReg(VirtReg.Width.W);
    }

    public VirtReg newPointerVirtReg() {
        return newVirtReg(VirtReg.Width.D);
    }

    public VirtReg newFloatVirtReg() {
        return newVirtReg(VirtReg.Width.F);
    }

    public int getVirtRegCount() {
        return virtRegCounter;
    }

    public void markUsedCalleeSaved(Register register) {
        usedCalleeSavedInt.add(register);
    }

    public void markUsedCalleeSaved(FloatRegister register) {
        usedCalleeSavedFloat.add(register);
    }

    public Set<Register> getUsedCalleeSavedInt() {
        return usedCalleeSavedInt;
    }

    public Set<FloatRegister> getUsedCalleeSavedFloat() {
        return usedCalleeSavedFloat;
    }

    @Override
    public String toString() {
        return name;
    }
}