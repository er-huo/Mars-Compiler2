package backend.riscv.text;

import backend.riscv.FrameObject;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

public class RiscvMem extends RiscvText {
    public enum MemType {
        LW, SW, LD, SD;

        public boolean isLoad() {
            return this == LW || this == LD;
        }
    }

    private final MemType type;
    private Reg rd;
    private Reg base;
    private int offset;
    private FrameObject frameObject;

    public RiscvMem(MemType type, Reg rd, Reg base, int offset) {
        this.type = type;
        this.rd = rd;
        this.base = base;
        this.offset = offset;
    }

    public RiscvMem(MemType type, Register rd, Register base, int offset) {
        this(type, PhysReg.of(rd), PhysReg.of(base), offset);
    }

    /** 寻址一个栈帧对象；偏移待 FrameLowering 回填。 */
    public RiscvMem(MemType type, Reg rd, Reg base, FrameObject frameObject) {
        this(type, rd, base, 0);
        this.frameObject = frameObject;
    }

    public FrameObject getFrameObject() {
        return frameObject;
    }

    public MemType getType() {
        return type;
    }

    public Reg getRd() {
        return rd;
    }

    public Reg getBase() {
        return base;
    }

    public int getOffset() {
        return offset;
    }

    public void setOffset(int offset) {
        this.offset = offset;
    }

    public void setBase(Reg base) {
        this.base = base;
    }

    @Override
    public List<Reg> defs() {
        return type.isLoad() ? regs(rd) : List.of();
    }

    @Override
    public List<Reg> uses() {
        return type.isLoad() ? regs(base) : regs(rd, base);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rd = replaced(rd, oldReg, newReg);
        base = replaced(base, oldReg, newReg);
    }

    @Override
    public String toString() {
        return type.toString().toLowerCase() + " " + rd + ", " + offset + "(" + base + ")";
    }
}