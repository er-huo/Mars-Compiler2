package backend.riscv.text.fake;

import backend.riscv.Register;
import backend.riscv.text.RiscvText;

public class La extends RiscvText {
    private final Register rd;
    private final String label;

    public La(Register rd, String label) {
        this.rd = rd;
        this.label = label;
    }

    @Override
    public String toString() {
        return "la " + rd + ", " + label;
    }
}