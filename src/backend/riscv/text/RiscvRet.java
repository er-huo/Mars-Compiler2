package backend.riscv.text;

import backend.riscv.Reg;

import java.util.List;

public class RiscvRet extends RiscvText {

    private final Reg returnValue;

    public RiscvRet() {
        this(null);
    }

    public RiscvRet(Reg returnValue) {
        this.returnValue = returnValue;
    }

    @Override
    public List<Reg> uses() {
        return regs(returnValue);
    }

    @Override
    public boolean isTerminator() {
        return true;
    }

    @Override
    public String toString() {
        return "ret";
    }
}
