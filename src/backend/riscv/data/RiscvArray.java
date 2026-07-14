package backend.riscv.data;

import java.util.List;

public class RiscvArray extends RiscvData {
    private final String label;
    private final List<Integer> values;

    public RiscvArray(String label, List<Integer> values) {
        this.label = label;
        this.values = values;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(".align 2\n");
        sb.append(label).append(":");
        for (Integer value : values) {
            sb.append("\n\t.word ").append(value);
        }
        return sb.toString();
    }
}