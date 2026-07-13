package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.Register;

//   FMV_S    fd, fs        寄存器间拷贝（fmv.s）
//   FMV_W_X  fd <- ireg    整数寄存器位模式搬到浮点寄存器（fmv.w.x）
//   FMV_X_W  ireg <- fd    浮点寄存器位模式搬到整数寄存器（fmv.x.w，32位）
//   FMV_X_D  ireg <- fd    双精度浮点寄存器位模式搬到整数寄存器（fmv.x.d，64位，变参用）
public class RiscvFloatMv extends RiscvText {
    public enum MvType {
        FMV_S, FMV_W_X, FMV_X_W, FMV_X_D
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

    // 把双精度浮点寄存器的 64 位位模式搬进整数寄存器（变参浮点传参用）。
    public static RiscvFloatMv toIntDouble(Register ireg, FloatRegister fs) {
        return new RiscvFloatMv(MvType.FMV_X_D, null, fs, ireg);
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
            case FMV_X_D -> "fmv.x.d " + ireg + ", " + fs;
        };
    }
}