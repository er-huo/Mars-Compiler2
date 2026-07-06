package midend.llvm.type;

public abstract class IrType {
    private final int size;
    private final int align;

    public IrType(int size, int align) {
        this.size = size;
        this.align = align;
    }

    public int getSizeOf() {
        return size;
    }

    public int getAlignOf() {
        return align;
    }
}
