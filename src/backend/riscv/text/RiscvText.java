package backend.riscv.text;

import backend.riscv.Reg;
import backend.riscv.RiscvAssembly;

import java.util.List;

public abstract class RiscvText extends RiscvAssembly {

    public List<Reg> defs() {
        return List.of();
    }

    public List<Reg> uses() {
        return List.of();
    }

    public void replaceReg(Reg oldReg, Reg newReg) {}

    public boolean isMove() {
        return false;
    }

    public boolean isTerminator() {
        return false;
    }

    protected static List<Reg> regs(Reg... candidates) {
        int count = 0;
        for (Reg candidate : candidates) {
            if (candidate != null) {
                count++;
            }
        }
        if (count == 0) {
            return List.of();
        }
        Reg[] packed = new Reg[count];
        int index = 0;
        for (Reg candidate : candidates) {
            if (candidate != null) {
                packed[index++] = candidate;
            }
        }
        return List.of(packed);
    }

    protected static Reg replaced(Reg field, Reg oldReg, Reg newReg) {
        return field == oldReg ? newReg : field;
    }
}