package backend.riscv.text;

import backend.riscv.FloatRegister;

// 单精度 → 双精度转换：fcvt.d.s fd, fs。用于变参函数（如 putf）的 float 实参提升为 double。
public class RiscvFcvtDS extends RiscvText {
    private final FloatRegister fd;
    private final FloatRegister fs;

    public RiscvFcvtDS(FloatRegister fd, FloatRegister fs) {
        this.fd = fd;
        this.fs = fs;
    }

    @Override
    public String toString() {
        return "fcvt.d.s " + fd + ", " + fs;
    }
}