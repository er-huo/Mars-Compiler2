package backend.riscv.text.fake;

import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;
import backend.riscv.text.RiscvText;

import java.util.List;

public class Mv extends RiscvText {
    private Reg rd;
    private Reg rs;

    public Mv(Reg rd, Reg rs) {
        this.rd = rd;
        this.rs = rs;
    }

    public Mv(Register rd, Register rs) {
        this(PhysReg.of(rd), PhysReg.of(rs));
    }

    public Reg getRd() {
        return rd;
    }

    public Reg getRs() {
        return rs;
    }

    @Override
    public List<Reg> defs() {
        return regs(rd);
    }

    @Override
    public List<Reg> uses() {
        return regs(rs);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rd = replaced(rd, oldReg, newReg);
        rs = replaced(rs, oldReg, newReg);
    }

    @Override
    public boolean isMove() {
        return true;
    }

    @Override
    public String toString() {
        return "mv " + rd + ", " + rs;
    }
}