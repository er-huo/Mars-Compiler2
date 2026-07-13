package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.Register;

//   FMV_S    fd, fs        寄存器间拷贝（fmv.s）
//   FMV_W_X  fd <- ireg    整数寄存器位模式搬到浮点寄存器（fmv.w.x）
//   FMV_X_W  ireg <- fd    浮点寄存器位模式搬到整数寄存器（fmv.x.w）
public class RiscvFloatMv extends RiscvText {
    public enum MvType {
        FMV_S, FMV_W_X, FMV_X_W
    }

    private final MvType type;
    private final FloatRegister fd;
    private final FloatRegister fs;
    private final Register ireg;

    public static RiscvFloatMv fmvS(FloatRegister fd, FloatRegister fs) {
        return new RiscvFloatMv(MvType.FMV_S, fd, fs, null);
    }

    public static RiscvFloatMv fromInt(FloatRegister fd, Register ireg) {
        return new RiscvFloatMv(MvType.FMV_W_X, fd, null, ireg);
    }

    public static RiscvFloatMv toInt(Register ireg, FloatRegister fs) {
        return new RiscvFloatMv(MvType.FMV_X_W, null, fs, ireg);
    }

    private RiscvFloatMv(MvType type, FloatRegister fd, FloatRegister fs, Register ireg) {
        this.type = type;
        this.fd = fd;
        this.fs = fs;
        this.ireg = ireg;
    }

    @Override
    public String toString() {
        return switch (type) {
            case FMV_S -> "fmv.s " + fd + ", " + fs;
            case FMV_W_X -> "fmv.w.x " + fd + ", " + ireg;
            case FMV_X_W -> "fmv.x.w " + ireg + ", " + fs;
        };
    }
}