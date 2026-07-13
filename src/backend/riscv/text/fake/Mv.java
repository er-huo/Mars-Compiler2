package backend.riscv.text.fake;

import backend.riscv.Register;
import backend.riscv.text.RiscvText;

public class Mv extends RiscvText {
    private final Register rd;
    private final Register rs;

    public Mv(Register rd, Register rs) {
        this.rd = rd;
        this.rs = rs;
    }

    @Override
    public String toString() {
        return "mv " + rd + ", " + rs;
    }
}