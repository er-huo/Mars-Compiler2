package backend.riscv.text;

import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

public class RiscvBranch extends RiscvText {
    public enum BranchType {
        BEQZ, BNEZ
    }

    private final BranchType type;
    private Reg rs;
    private String label;

    public RiscvBranch(BranchType type, Reg rs, String label) {
        this.type = type;
        this.rs = rs;
        this.label = label;
    }

    public RiscvBranch(BranchType type, Register rs, String label) {
        this(type, PhysReg.of(rs), label);
    }

    public BranchType getType() {
        return type;
    }

    public Reg getRs() {
        return rs;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    @Override
    public List<Reg> uses() {
        return regs(rs);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rs = replaced(rs, oldReg, newReg);
    }

    @Override
    public boolean isTerminator() {
        return true;
    }

    @Override
    public String toString() {
        return type.toString().toLowerCase() + " " + rs + ", " + label;
    }
}