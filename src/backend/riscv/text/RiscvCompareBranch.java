package backend.riscv.text;

import backend.riscv.Reg;

import java.util.List;

public class RiscvCompareBranch extends RiscvText {

    public enum BranchType {
        BEQ, BNE, BLT, BGE
    }

    private final BranchType type;
    private Reg rs1;
    private Reg rs2;
    private String label;

    public RiscvCompareBranch(BranchType type, Reg rs1, Reg rs2, String label) {
        this.type = type;
        this.rs1 = rs1;
        this.rs2 = rs2;
        this.label = label;
    }

    public BranchType getType() {
        return type;
    }

    public Reg getRs1() {
        return rs1;
    }

    public Reg getRs2() {
        return rs2;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    @Override
    public List<Reg> uses() {
        return regs(rs1, rs2);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rs1 = replaced(rs1, oldReg, newReg);
        rs2 = replaced(rs2, oldReg, newReg);
    }

    @Override
    public boolean isTerminator() {
        return true;
    }

    @Override
    public String toString() {
        return type.toString().toLowerCase() + " " + rs1 + ", " + rs2 + ", " + label;
    }
}