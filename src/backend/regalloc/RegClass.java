package backend.regalloc;

import backend.riscv.FloatRegister;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;
import backend.riscv.VirtReg;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public enum RegClass {

    /** 整型：t0-t6 + a0-a7 + s0-s11 = 27 个 */
    INT(buildInt()),

    /** 浮点：ft0-ft11 + fa0-fa7 + fs0-fs11 = 32 个。 */
    FLOAT(buildFloat());

    /** 可分配池，按「caller-saved 优先」排序：优先用无需在函数头尾存取的寄存器。 */
    private final List<PhysReg> pool;
    private final Set<PhysReg> poolSet;

    RegClass(List<PhysReg> pool) {
        this.pool = pool;
        this.poolSet = new LinkedHashSet<>(pool);
    }

    public List<PhysReg> pool() {
        return pool;
    }

    public int size() {
        return pool.size();
    }

    public boolean isFloat() {
        return this == FLOAT;
    }

    /** 该寄存器是否属于本堆，且需要参与干涉图。 */
    public boolean covers(Reg reg) {
        if (reg == null || reg.isFloat() != isFloat()) {
            return false;
        }
        // 虚拟寄存器一律参与；物理寄存器只有在池内（可着色）时才参与——
        return reg.isVirtual() || poolSet.contains(reg);
    }

    public boolean isCalleeSaved(PhysReg reg) {
        return reg.isFloat()
                ? PhysReg.isCalleeSaved(reg.floatReg())
                : PhysReg.isCalleeSaved(reg.intReg());
    }

    /** 溢出槽字节数：指针 8 字节，i32 / float 4 字节。 */
    public static int slotBytes(VirtReg reg) {
        return reg.width() == VirtReg.Width.D ? 8 : 4;
    }

    private static List<PhysReg> buildInt() {
        List<PhysReg> pool = new ArrayList<>();
        for (Register register : new Register[]{
                Register.T0, Register.T1, Register.T2, Register.T3,
                Register.T4, Register.T5, Register.T6,
                Register.A0, Register.A1, Register.A2, Register.A3,
                Register.A4, Register.A5, Register.A6, Register.A7,
                Register.S0, Register.S1, Register.S2, Register.S3,
                Register.S4, Register.S5, Register.S6, Register.S7,
                Register.S8, Register.S9, Register.S10, Register.S11}) {
            pool.add(PhysReg.of(register));
        }
        return List.copyOf(pool);
    }

    private static List<PhysReg> buildFloat() {
        List<PhysReg> pool = new ArrayList<>();
        for (FloatRegister register : new FloatRegister[]{
                FloatRegister.FT0, FloatRegister.FT1, FloatRegister.FT2, FloatRegister.FT3,
                FloatRegister.FT4, FloatRegister.FT5, FloatRegister.FT6, FloatRegister.FT7,
                FloatRegister.FT8, FloatRegister.FT9, FloatRegister.FT10, FloatRegister.FT11,
                FloatRegister.FA0, FloatRegister.FA1, FloatRegister.FA2, FloatRegister.FA3,
                FloatRegister.FA4, FloatRegister.FA5, FloatRegister.FA6, FloatRegister.FA7,
                FloatRegister.FS0, FloatRegister.FS1, FloatRegister.FS2, FloatRegister.FS3,
                FloatRegister.FS4, FloatRegister.FS5, FloatRegister.FS6, FloatRegister.FS7,
                FloatRegister.FS8, FloatRegister.FS9, FloatRegister.FS10, FloatRegister.FS11}) {
            pool.add(PhysReg.of(register));
        }
        return List.copyOf(pool);
    }
}