package backend.riscv.text.fake;

import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;
import backend.riscv.text.RiscvText;

import java.util.List;

public class La extends RiscvText {
    private Reg rd;
    private final String label;

    public La(Reg rd, String label) {
        this.rd = rd;
        this.label = label;
    }

    public La(Register rd, String label) {
        this(PhysReg.of(rd), label);
    }

    public Reg getRd() {
        return rd;
    }

    public String getLabel() {
        return label;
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
        return "la " + rd + ", " + label;
    }
}