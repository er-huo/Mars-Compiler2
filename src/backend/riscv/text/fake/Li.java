package backend.riscv.text.fake;

import backend.riscv.Register;
import backend.riscv.text.RiscvText;

public class Li extends RiscvText {
    private final Register rd;
    private final int value;

    public Li(Register rd, int value) {
        this.rd = rd;
        this.value = value;
    }

    @Override
    public String toString() {
        return "li " + rd + ", " + value;
    }
}