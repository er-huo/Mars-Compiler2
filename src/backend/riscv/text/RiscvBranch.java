package backend.riscv.text;

import backend.riscv.Register;

public class RiscvBranch extends RiscvText {
    public enum BranchType {
        BEQZ, BNEZ
    }

    private final BranchType type;
    private final Register rs;
    private final String label;

    public RiscvBranch(BranchType type, Register rs, String label) {
        this.type = type;
        this.rs = rs;
        this.label = label;
    }

    @Override
    public String toString() {
        return type.toString().toLowerCase() + " " + rs + ", " + label;
    }
}