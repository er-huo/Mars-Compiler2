package backend.riscv.text;

import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

public class RiscvUnary extends RiscvText {
    public enum UnaryType {
        SEQZ, SNEZ, NEG, NEGW, NOT, SEXT_W
    }

    private final UnaryType type;
    private Reg rd;
    private Reg rs;

    public RiscvUnary(UnaryType type, Reg rd, Reg rs) {
        this.type = type;
        this.rd = rd;
        this.rs = rs;
    }

    public RiscvUnary(UnaryType type, Register rd, Register rs) {
        this(type, PhysReg.of(rd), PhysReg.of(rs));
    }

    public UnaryType getType() {
        return type;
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
    public String toString() {
        String op = switch (type) {
            case SEXT_W -> "sext.w";
            default -> type.toString().toLowerCase();
        };
        return op + " " + rd + ", " + rs;
    }
}