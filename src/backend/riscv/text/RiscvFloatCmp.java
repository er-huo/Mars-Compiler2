package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

public class RiscvFloatCmp extends RiscvText {
    public enum CmpType {
        FEQ_S, FLT_S, FLE_S
    }

    private final CmpType type;
    private Reg rd;
    private Reg rs1;
    private Reg rs2;

    public RiscvFloatCmp(CmpType type, Reg rd, Reg rs1, Reg rs2) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = rs2;
    }

    public RiscvFloatCmp(CmpType type, Register rd, FloatRegister rs1, FloatRegister rs2) {
        this(type, PhysReg.of(rd), PhysReg.of(rs1), PhysReg.of(rs2));
    }

    public CmpType getType() {
        return type;
    }

    @Override
    public List<Reg> defs() {
        return regs(rd);
    }

    @Override
    public List<Reg> uses() {
        return regs(rs1, rs2);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rd = replaced(rd, oldReg, newReg);
        rs1 = replaced(rs1, oldReg, newReg);
        rs2 = replaced(rs2, oldReg, newReg);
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