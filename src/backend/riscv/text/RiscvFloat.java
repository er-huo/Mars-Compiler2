package backend.riscv.text;

import backend.riscv.FloatRegister;

public class RiscvFloat extends RiscvText {
    public enum FloatType {
        FADD_S, FSUB_S, FMUL_S, FDIV_S
    }

    private final FloatType type;
    private final FloatRegister rd;
    private final FloatRegister rs1;
    private final FloatRegister rs2;

    public RiscvFloat(FloatType type, FloatRegister rd, FloatRegister rs1, FloatRegister rs2) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = rs2;
    }

    @Override
    public String toString() {
        String op = switch (type) {
            case FADD_S -> "fadd.s";
            case FSUB_S -> "fsub.s";
            case FMUL_S -> "fmul.s";
            case FDIV_S -> "fdiv.s";
        };
        return op + " " + rd + ", " + rs1 + ", " + rs2;
    }
}