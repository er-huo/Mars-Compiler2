package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.PhysReg;
import backend.riscv.Reg;

import java.util.List;

// 单精度 → 双精度转换：fcvt.d.s fd, fs。用于变参函数（如 putf）的 float 实参提升为 double。
public class RiscvFcvtDS extends RiscvText {
    private Reg fd;
    private Reg fs;

    public RiscvFcvtDS(Reg fd, Reg fs) {
        this.fd = fd;
        this.fs = fs;
    }

    public RiscvFcvtDS(FloatRegister fd, FloatRegister fs) {
        this(PhysReg.of(fd), PhysReg.of(fs));
    }

    @Override
    public List<Reg> defs() {
        return regs(fd);
    }

    @Override
    public List<Reg> uses() {
        return regs(fs);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        fd = replaced(fd, oldReg, newReg);
        fs = replaced(fs, oldReg, newReg);
    }

    @Override
    public String toString() {
        return "fcvt.d.s " + fd + ", " + fs;
    }
}