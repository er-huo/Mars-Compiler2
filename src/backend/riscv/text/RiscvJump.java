package backend.riscv.text;

public class RiscvJump extends RiscvText {
    private final String label;

    public RiscvJump(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return "j " + label;
    }
}