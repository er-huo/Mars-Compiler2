package backend.riscv.data;

// 全局标量：label: .word value
public class RiscvWord extends RiscvData {
    private final String label;
    private final int value;

    public RiscvWord(String label, int value) {
        this.label = label;
        this.value = value;
    }

    @Override
    public String toString() {
        return ".align 2\n" + label + ":\n\t.word " + value;
    }
}