package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.ArrayList;
import java.util.List;

public class RiscvCall extends RiscvText {

    private static final List<Reg> CLOBBERED = buildClobbered();

    private final String label;
    private final List<Reg> argRegs = new ArrayList<>();

    public RiscvCall(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public void addArgReg(Register register) {
        argRegs.add(PhysReg.of(register));
    }

    public void addArgReg(FloatRegister register) {
        argRegs.add(PhysReg.of(register));
    }

    @Override
    public List<Reg> defs() {
        return CLOBBERED;
    }

    @Override
    public List<Reg> uses() {
        return List.copyOf(argRegs);
    }

    @Override
    public String toString() {
        return "call " + label;
    }

    private static List<Reg> buildClobbered() {
        List<Reg> clobbered = new ArrayList<>();
        for (Register register : PhysReg.CALLER_SAVED_INT) {
            clobbered.add(PhysReg.of(register));
        }
        for (FloatRegister register : PhysReg.CALLER_SAVED_FLOAT) {
            clobbered.add(PhysReg.of(register));
        }
        return List.copyOf(clobbered);
    }
}