package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

/** 整型 ↔ 浮点转换（跨寄存器堆）。 */
public class RiscvConvert extends RiscvText {
    public enum ConvertType {
        F_FROM_I,  // fcvt.s.w
        I_FROM_F   // fcvt.w.s
    }

    private final ConvertType type;
    private Reg freg;
    private Reg ireg;

    public RiscvConvert(ConvertType type, Reg freg, Reg ireg) {
        this.type = type;
        this.freg = freg;
        this.ireg = ireg;
    }

    public RiscvConvert(ConvertType type, FloatRegister freg, Register ireg) {
        this(type, PhysReg.of(freg), PhysReg.of(ireg));
    }

    public ConvertType getType() {
        return type;
    }

    @Override
    public List<Reg> defs() {
        return type == ConvertType.F_FROM_I ? regs(freg) : regs(ireg);
    }

    @Override
    public List<Reg> uses() {
        return type == ConvertType.F_FROM_I ? regs(ireg) : regs(freg);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        freg = replaced(freg, oldReg, newReg);
        ireg = replaced(ireg, oldReg, newReg);
    }

    @Override
    public String toString() {
        return switch (type) {
            case F_FROM_I -> "fcvt.s.w " + freg + ", " + ireg;
            case I_FROM_F -> "fcvt.w.s " + ireg + ", " + freg + ", rtz";
        };
    }
}