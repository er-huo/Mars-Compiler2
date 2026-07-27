package backend.riscv;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class PhysReg implements Reg {

    private static final Map<Register, PhysReg> INT_CACHE = new EnumMap<>(Register.class);
    private static final Map<FloatRegister, PhysReg> FLOAT_CACHE = new EnumMap<>(FloatRegister.class);

    static {
        for (Register register : Register.values()) {
            INT_CACHE.put(register, new PhysReg(register, null));
        }
        for (FloatRegister register : FloatRegister.values()) {
            FLOAT_CACHE.put(register, new PhysReg(null, register));
        }
    }

    private final Register intReg;
    private final FloatRegister floatReg;

    private PhysReg(Register intReg, FloatRegister floatReg) {
        this.intReg = intReg;
        this.floatReg = floatReg;
    }

    public static PhysReg of(Register register) {
        return register == null ? null : INT_CACHE.get(register);
    }

    public static PhysReg of(FloatRegister register) {
        return register == null ? null : FLOAT_CACHE.get(register);
    }

    public Register intReg() {
        return intReg;
    }

    public FloatRegister floatReg() {
        return floatReg;
    }

    @Override
    public boolean isFloat() {
        return floatReg != null;
    }

    @Override
    public boolean isVirtual() {
        return false;
    }

    @Override
    public String toString() {
        return isFloat() ? floatReg.toString() : intReg.toString();
    }

    /** 调用者保存（caller-saved）整型寄存器：跨越 call 后不保证存活。 */
    public static final List<Register> CALLER_SAVED_INT = List.of(
            Register.RA,
            Register.T0, Register.T1, Register.T2, Register.T3,
            Register.T4, Register.T5, Register.T6,
            Register.A0, Register.A1, Register.A2, Register.A3,
            Register.A4, Register.A5, Register.A6, Register.A7);

    /** 调用者保存浮点寄存器。 */
    public static final List<FloatRegister> CALLER_SAVED_FLOAT = List.of(
            FloatRegister.FT0, FloatRegister.FT1, FloatRegister.FT2, FloatRegister.FT3,
            FloatRegister.FT4, FloatRegister.FT5, FloatRegister.FT6, FloatRegister.FT7,
            FloatRegister.FT8, FloatRegister.FT9, FloatRegister.FT10, FloatRegister.FT11,
            FloatRegister.FA0, FloatRegister.FA1, FloatRegister.FA2, FloatRegister.FA3,
            FloatRegister.FA4, FloatRegister.FA5, FloatRegister.FA6, FloatRegister.FA7);

    /** 被调用者保存（callee-saved）整型寄存器：可安全跨越 call，但需在函数头尾存取。 */
    public static final List<Register> CALLEE_SAVED_INT = List.of(
            Register.S0, Register.S1, Register.S2, Register.S3,
            Register.S4, Register.S5, Register.S6, Register.S7,
            Register.S8, Register.S9, Register.S10, Register.S11);

    /** 被调用者保存浮点寄存器。 */
    public static final List<FloatRegister> CALLEE_SAVED_FLOAT = List.of(
            FloatRegister.FS0, FloatRegister.FS1, FloatRegister.FS2, FloatRegister.FS3,
            FloatRegister.FS4, FloatRegister.FS5, FloatRegister.FS6, FloatRegister.FS7,
            FloatRegister.FS8, FloatRegister.FS9, FloatRegister.FS10, FloatRegister.FS11);

    public static boolean isCalleeSaved(Register register) {
        return CALLEE_SAVED_INT.contains(register);
    }

    public static boolean isCalleeSaved(FloatRegister register) {
        return CALLEE_SAVED_FLOAT.contains(register);
    }
}