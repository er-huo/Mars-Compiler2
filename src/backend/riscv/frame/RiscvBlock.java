package backend.riscv.frame;

import backend.riscv.text.RiscvText;

import java.util.ArrayList;
import java.util.List;

public class RiscvBlock {

    private final String label;
    private final RiscvFunction function;
    private final List<RiscvText> instructions = new ArrayList<>();
    private final List<RiscvBlock> successors = new ArrayList<>();
    private final List<RiscvBlock> predecessors = new ArrayList<>();
    private int loopDepth = 0;

    public RiscvBlock(String label, RiscvFunction function) {
        this.label = label;
        this.function= function;
    }

    public String getLabel() {
        return label;
    }

    public RiscvFunction getFunction() {
        return function;
    }

    public List<RiscvText> getInstructions() {
        return instructions;
    }

    public void add(RiscvText instruction) {
        instructions.add(instruction);
    }

    public void addBeforeTerminator(RiscvText instruction) {
        int index = instructions.size();
        while (index > 0 && instructions.get(index - 1).isTerminator()) {
            index--;
        }
        instructions.add(index, instruction);
    }

    public void replaceInstructions(List<RiscvText> replacement) {
        instructions.clear();
        instructions.addAll(replacement);
    }

    public List<RiscvBlock> getSuccessors() {
        return successors;
    }

    public List<RiscvBlock> getPredecessors() {
        return predecessors;
    }

    public void linkTo(RiscvBlock successor) {
        if (!successors.contains(successor)) {
            successors.add(successor);
        }
        if (!successor.predecessors.contains(this)) {
            successor.predecessors.add(this);
        }
    }

    public int getLoopDepth() {
        return loopDepth;
    }

    public void setLoopDepth(int loopDepth) {
        this.loopDepth = loopDepth;
    }

    @Override
    public String toString() {
        return label;
    }
}