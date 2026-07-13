package backend.riscv.data;

// 全局字符串：label: .string "..." 直接使用原文
public class RiscvAsciz extends RiscvData {
    private final String label;
    private final String content;

    public RiscvAsciz(String label, String content) {
        this.label = label;
        this.content = content;
    }

    @Override
    public String toString() {
        return label + ":\n\t.string \"" + content + "\"";
    }
}