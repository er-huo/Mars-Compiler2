package backend.riscv.text;

import backend.riscv.Register;

public class RiscvMem extends RiscvText {
    public enum MemType {
        LW, SW, LD, SD
    }

    private final MemType type;
    private final Register rd;
    private final Register base;
    private final int offset;

    public RiscvMem(MemType type, Register rd, Register base, int offset) {
        this.type = type;
        this.rd = rd;
        this.base = base;
        this.offset = offset;
    }

    @Override
    public String toString() {
        return type.toString().toLowerCase() + " " + rd + ", " + offset + "(" + base + ")";
    }
}