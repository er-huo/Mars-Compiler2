package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.Register;

public class RiscvConvert extends RiscvText {
    public enum ConvertType {
        F_FROM_I,  // fcvt.s.w
        I_FROM_F   // fcvt.w.s
    }

    private final ConvertType type;
    private final FloatRegister freg;
    private final Register ireg;

    public RiscvConvert(ConvertType type, FloatRegister freg, Register ireg) {
        this.type = type;
        this.freg = freg;
        this.ireg = ireg;
    }

    @Override
    public String toString() {
        return switch (type) {
            case F_FROM_I -> "fcvt.s.w " + freg + ", " + ireg;
            case I_FROM_F -> "fcvt.w.s " + ireg + ", " + freg + ", rtz";
        };
    }
}