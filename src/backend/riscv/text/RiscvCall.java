package backend.riscv.text;

public class RiscvCall extends RiscvText {
    private final String label;

    public RiscvCall(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return "call " + label;
    }
}