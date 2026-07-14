package backend.riscv.text;

import backend.riscv.FloatRegister;
import backend.riscv.Register;

public class RiscvFloatMem extends RiscvText {
    public enum MemType {
        FLW, FSW
    }

    private final MemType type;
    private final FloatRegister fd;
    private final Register base;
    private final int offset;

    public RiscvFloatMem(MemType type, FloatRegister fd, Register base, int offset) {
        this.type = type;
        this.fd = fd;
        this.base = base;
        this.offset = offset;
    }

    @Override
    public String toString() {
        return type.toString().toLowerCase() + " " + fd + ", " + offset + "(" + base + ")";
    }
}