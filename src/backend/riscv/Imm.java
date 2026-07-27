package backend.riscv;

public final class Imm {

    public static final int IMM12_MIN = -2048;
    public static final int IMM12_MAX = 2047;

    private Imm() {
    }

    public static boolean fitsImm12(int imm) {
        return imm >= IMM12_MIN && imm <= IMM12_MAX;
    }
}