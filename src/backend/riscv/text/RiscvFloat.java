package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.PhysReg;
import backend.riscv.Reg;

import java.util.List;

public class RiscvFloat extends RiscvText {
    public enum FloatType {
        FADD_S, FSUB_S, FMUL_S, FDIV_S
    }

    private final FloatType type;
    private Reg rd;
    private Reg rs1;
    private Reg rs2;

    public RiscvFloat(FloatType type, Reg rd, Reg rs1, Reg rs2) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = rs2;
    }

    public RiscvFloat(FloatType type, FloatRegister rd, FloatRegister rs1, FloatRegister rs2) {
        this(type, PhysReg.of(rd), PhysReg.of(rs1), PhysReg.of(rs2));
    }

    public FloatType getType() {
        return type;
    }

    public Reg getRd() {
        return rd;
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
            case FADD_S -> "fadd.s";
            case FSUB_S -> "fsub.s";
            case FMUL_S -> "fmul.s";
            case FDIV_S -> "fdiv.s";
        };
        return op + " " + rd + ", " + rs1 + ", " + rs2;
    }
}