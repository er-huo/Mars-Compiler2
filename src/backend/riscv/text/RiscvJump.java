package backend.riscv.text;

public class RiscvJump extends RiscvText {
    private String label;

    public RiscvJump(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    @Override
    public boolean isTerminator() {
        return true;
    }

    @Override
    public String toString() {
        return "j " + label;
    }
}