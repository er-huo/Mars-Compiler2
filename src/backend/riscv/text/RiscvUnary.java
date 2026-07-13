package backend.riscv.text;

import backend.riscv.Register;

public class RiscvUnary extends RiscvText {
    public enum UnaryType {
        SEQZ, SNEZ, NEG, NEGW, NOT, SEXT_W
    }

    private final UnaryType type;
    private final Register rd;
    private final Register rs;

    public RiscvUnary(UnaryType type, Register rd, Register rs) {
        this.type = type;
        this.rd = rd;
        this.rs = rs;
    }

    @Override
    public String toString() {
        String op = switch (type) {
            case SEXT_W -> "sext.w";
            default -> type.toString().toLowerCase();
        };
        return op + " " + rd + ", " + rs;
    }
}