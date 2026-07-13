package backend;

import backend.riscv.RiscvAssembly;
import backend.riscv.data.RiscvData;
import backend.riscv.text.RiscvText;

import java.util.ArrayList;

public class RiscvModule {
    private final ArrayList<RiscvData> dataSegment = new ArrayList<>();
    private final ArrayList<RiscvText> textSegment = new ArrayList<>();

    public void addData(RiscvData data) {
        dataSegment.add(data);
    }

    public void addText(RiscvText text) {
        textSegment.add(text);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();

        sb.append(".data\n");
        for (RiscvData data : dataSegment) {
            sb.append(data).append('\n');
        }
        sb.append('\n');

        sb.append(".text\n");
        sb.append("\t.globl main\n");
        for (RiscvText text : textSegment) {
            if (text.toString().endsWith(":")) {
                sb.append(text).append('\n');
            } else {
                sb.append('\t').append(text).append('\n');
            }
        }
        return sb.toString();
    }
}