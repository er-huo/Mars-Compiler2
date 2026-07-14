package backend.riscv.data;

import java.util.List;

public class RiscvArray extends RiscvData {
    public record Segment(int offset, int value) {
    }

    private final String label;
    private final List<Segment> segments;
    private final int totalWords;

    public RiscvArray(String label, List<Segment> segments, int totalWords) {
        this.label = label;
        this.segments = segments;
        this.totalWords = totalWords;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(".align 2\n");
        sb.append(label).append(":");

        int cursor = 0;
        for (Segment seg : segments) {
            if (seg.offset() > cursor) {
                sb.append("\n\t.zero ").append((seg.offset() - cursor) * 4);
            }
            sb.append("\n\t.word ").append(seg.value());
            cursor = seg.offset() + 1;
        }
        if (cursor < totalWords) {
            sb.append("\n\t.zero ").append((totalWords - cursor) * 4);
        }
        if (segments.isEmpty() && totalWords == 0) {
            sb.append("\n\t.zero 0");
        }
        return sb.toString();
    }
}