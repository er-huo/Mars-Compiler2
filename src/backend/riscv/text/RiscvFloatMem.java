package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.FrameObject;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

public class RiscvFloatMem extends RiscvText {
    public enum MemType {
        FLW, FSW,
        FLD, FSD;

        public boolean isLoad() {
            return this == FLW || this == FLD;
        }
    }

    private final MemType type;
    private Reg fd;
    private Reg base;
    private int offset;
    private FrameObject frameObject;

    public RiscvFloatMem(MemType type, Reg fd, Reg base, int offset) {
        this.type = type;
        this.fd = fd;
        this.base = base;
        this.offset = offset;
    }

    public RiscvFloatMem(MemType type, FloatRegister fd, Register base, int offset) {
        this(type, PhysReg.of(fd), PhysReg.of(base), offset);
    }

    /** 寻址一个栈帧对象；偏移待 FrameLowering 回填。 */
    public RiscvFloatMem(MemType type, Reg fd, Reg base, FrameObject frameObject) {
        this(type, fd, base, 0);
        this.frameObject = frameObject;
    }

    public FrameObject getFrameObject() {
        return frameObject;
    }

    public MemType getType() {
        return type;
    }

    public Reg getFd() {
        return fd;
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
        return type.isLoad() ? regs(fd) : List.of();
    }

    @Override
    public List<Reg> uses() {
        return type.isLoad() ? regs(base) : regs(fd, base);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        fd = replaced(fd, oldReg, newReg);
        base = replaced(base, oldReg, newReg);
    }

    @Override
    public String toString() {
        return type.toString().toLowerCase() + " " + fd + ", " + offset + "(" + base + ")";
    }
}