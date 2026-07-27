package backend.riscv.frame;

import backend.riscv.Reg;
import backend.riscv.data.RiscvData;
import backend.riscv.text.RiscvText;

import java.util.ArrayList;
import java.util.List;

public class RiscvModule {

    private final List<RiscvData> dataSegment = new ArrayList<>();
    private final List<RiscvFunction> functions = new ArrayList<>();

    public void addData(RiscvData data) {
        dataSegment.add(data);
    }

    public List<RiscvData> getDataSegment() {
        return dataSegment;
    }

    public void addFunction(RiscvFunction function) {
        functions.add(function);
    }

    public List<RiscvFunction> getFunctions() {
        return functions;
    }

    @Override
    public String toString() {
        verifyAllPhysical();

        StringBuilder sb = new StringBuilder();
        sb.append(".data\n");
        for (RiscvData data : dataSegment) {
            sb.append(data).append('\n');
        }
        sb.append('\n');

        sb.append(".text\n");
        sb.append("\t.globl main\n");
        for (RiscvFunction function : functions) {
            sb.append(function.getName()).append(":\n");
            for (RiscvBlock block : function.getBlocks()) {
                sb.append(block.getLabel()).append(":\n");
                for (RiscvText instruction : block.getInstructions()) {
                    sb.append('\t').append(instruction).append('\n');
                }
            }
        }
        return sb.toString();
    }

    /**
     * 渲染前的自检：断言不存在虚拟寄存器残留，失败时精确报出函数/块/指令。
     */
    private void verifyAllPhysical() {
        for (RiscvFunction function : functions) {
            for (RiscvBlock block : function.getBlocks()) {
                for (RiscvText instruction : block.getInstructions()) {
                    checkNoVirtual(function, block, instruction, instruction.defs());
                    checkNoVirtual(function, block, instruction, instruction.uses());
                }
            }
        }
    }

    private static void checkNoVirtual(RiscvFunction function, RiscvBlock block,
                                       RiscvText instruction, List<Reg> registers) {
        for (Reg register : registers) {
            if (register.isVirtual()) {
                throw new IllegalStateException(
                        "virtual register " + register + " reached assembly emission in "
                                + function.getName() + " / " + block.getLabel()
                                + " : " + instruction);
            }
        }
    }
}