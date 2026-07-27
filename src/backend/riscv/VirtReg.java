package backend.riscv;

public final class VirtReg implements Reg {

    public enum Width {
        W,
        D,
        F
    }

    private final int id;
    private final Width width;

    public VirtReg(int id, Width width) {
        this.id = id;
        this.width = width;
    }

    public int id() {
        return id;
    }

    public Width width() {
        return width;
    }

    @Override
    public boolean isFloat() {
        return width == Width.F;
    }

    @Override
    public boolean isVirtual() {
        return true;
    }

    @Override
    public String toString() {
        // 故意非法：泄漏到汇编时让汇编器立即报错。
        return (isFloat() ? "%fv" : "%v") + id;
    }
}