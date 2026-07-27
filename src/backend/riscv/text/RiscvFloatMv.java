package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

//   FMV_S    fd, fs        寄存器间拷贝（fmv.s）
//   FMV_W_X  fd <- ireg    整数寄存器位模式搬到浮点寄存器（fmv.w.x）
//   FMV_X_W  ireg <- fd    浮点寄存器位模式搬到整数寄存器（fmv.x.w，32位）
//   FMV_X_D  ireg <- fd    双精度浮点寄存器位模式搬到整数寄存器（fmv.x.d，64位，变参用）
public class RiscvFloatMv extends RiscvText {
    public enum MvType {
        FMV_S, FMV_W_X, FMV_X_W, FMV_X_D
    }

    private final MvType type;
    private Reg fd;
    private Reg fs;
    private Reg ireg;

    public static RiscvFloatMv fmvS(Reg fd, Reg fs) {
        return new RiscvFloatMv(MvType.FMV_S, fd, fs, null);
    }

    public static RiscvFloatMv fmvS(FloatRegister fd, FloatRegister fs) {
        return fmvS(PhysReg.of(fd), PhysReg.of(fs));
    }

    public static RiscvFloatMv fromInt(Reg fd, Reg ireg) {
        return new RiscvFloatMv(MvType.FMV_W_X, fd, null, ireg);
    }

    public static RiscvFloatMv fromInt(FloatRegister fd, Register ireg) {
        return fromInt(PhysReg.of(fd), PhysReg.of(ireg));
    }

    public static RiscvFloatMv toInt(Reg ireg, Reg fs) {
        return new RiscvFloatMv(MvType.FMV_X_W, null, fs, ireg);
    }

    public static RiscvFloatMv toInt(Register ireg, FloatRegister fs) {
        return toInt(PhysReg.of(ireg), PhysReg.of(fs));
    }

    // 把双精度浮点寄存器的 64 位位模式搬进整数寄存器（变参浮点传参用）。
    public static RiscvFloatMv toIntDouble(Reg ireg, Reg fs) {
        return new RiscvFloatMv(MvType.FMV_X_D, null, fs, ireg);
    }

    public static RiscvFloatMv toIntDouble(Register ireg, FloatRegister fs) {
        return toIntDouble(PhysReg.of(ireg), PhysReg.of(fs));
    }

    private RiscvFloatMv(MvType type, Reg fd, Reg fs, Reg ireg) {
        this.type = type;
        this.fd = fd;
        this.fs = fs;
        this.ireg = ireg;
    }

    public MvType getType() {
        return type;
    }

    @Override
    public List<Reg> defs() {
        return switch (type) {
            case FMV_S, FMV_W_X -> regs(fd);
            case FMV_X_W, FMV_X_D -> regs(ireg);
        };
    }

    @Override
    public List<Reg> uses() {
        return switch (type) {
            case FMV_S, FMV_X_W, FMV_X_D -> regs(fs);
            case FMV_W_X -> regs(ireg);
        };
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        fd = replaced(fd, oldReg, newReg);
        fs = replaced(fs, oldReg, newReg);
        ireg = replaced(ireg, oldReg, newReg);
    }

    @Override
    public boolean isMove() {
        return type == MvType.FMV_S;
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