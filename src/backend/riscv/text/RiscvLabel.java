package backend.riscv.text;

public class RiscvLabel extends RiscvText {
    private final String label;

    public RiscvLabel(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label + ":";
    }
}