package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.Register;

public class RiscvFloatCmp extends RiscvText {
    public enum CmpType {
        FEQ_S, FLT_S, FLE_S
    }

    private final CmpType type;
    private final Register rd;
    private final FloatRegister rs1;
    private final FloatRegister rs2;

    public RiscvFloatCmp(CmpType type, Register rd, FloatRegister rs1, FloatRegister rs2) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = rs2;
    }

    @Override
    public String toString() {
        String op = switch (type) {
            case FEQ_S -> "feq.s";
            case FLT_S -> "flt.s";
            case FLE_S -> "fle.s";
        };
        return op + " " + rd + ", " + rs1 + ", " + rs2;
    }
}