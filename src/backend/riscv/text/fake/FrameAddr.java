package backend.riscv.text.fake;

import backend.riscv.FrameObject;
import backend.riscv.Reg;
import backend.riscv.text.RiscvText;

import java.util.List;

public class FrameAddr extends RiscvText {

    private Reg rd;
    private final FrameObject frameObject;

    public FrameAddr(Reg rd, FrameObject frameObject) {
        this.rd = rd;
        this.frameObject = frameObject;
    }

    public Reg getRd() {
        return rd;
    }

    public FrameObject getFrameObject() {
        return frameObject;
    }

    @Override
    public List<Reg> defs() {
        return regs(rd);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rd = replaced(rd, oldReg, newReg);
    }

    @Override
    public String toString() {
        // 正常流程下不会走到发射：FrameLowering 必已把它 lower 掉。
        // 故意输出非法汇编，让残留立刻暴露。
        return "<frameaddr " + rd + ", " + frameObject + ">";
    }
}