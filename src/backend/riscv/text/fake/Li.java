package backend.riscv.text.fake;

import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;
import backend.riscv.text.RiscvText;

import java.util.List;

public class Li extends RiscvText {
    private Reg rd;
    private final int value;

    public Li(Reg rd, int value) {
        this.rd = rd;
        this.value = value;
    }

    public Li(Register rd, int value) {
        this(PhysReg.of(rd), value);
    }

    public Reg getRd() {
        return rd;
    }

    public int getValue() {
        return value;
    }

    @Override
    public List<Reg> defs() {
        return regs(rd);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rd = replaced(rd, oldReg, newReg);
    }

    @Override
    public String toString() {
        return "li " + rd + ", " + value;
    }
}