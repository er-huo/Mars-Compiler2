package backend.riscv;

public class FrameObject {

    public enum Kind {
        /** 传出参数区，ABI 要求位于 sp+0 起。 */
        OUTGOING_ARG,
        /** 返回地址保存槽。 */
        RA,
        /** 被调用者保存寄存器的保存槽。 */
        CALLEE_SAVED,
        /** 寄存器分配产生的溢出槽：高频、小，尽量落在 imm12 范围内。 */
        SPILL,
        /** 局部 alloca 对象：可能很大，排在最后。 */
        ALLOCA,
        /** 传入的栈参数：位于**调用者**帧内，偏移 = frameSize + index*8。 */
        INCOMING_ARG
    }

    private final Kind kind;
    private final int size;
    private final int align;
    /** INCOMING_ARG 用：在传入栈参数序列中的下标。其余为 -1。 */
    private final int incomingIndex;

    private int offset = Integer.MIN_VALUE;

    public FrameObject(Kind kind, int size, int align) {
        this(kind, size, align, -1);
    }

    public FrameObject(Kind kind, int size, int align, int incomingIndex) {
        this.kind = kind;
        this.size = size;
        this.align = align;
        this.incomingIndex = incomingIndex;
    }

    public Kind getKind() {
        return kind;
    }

    public int getSize() {
        return size;
    }

    public int getAlign() {
        return align;
    }

    public int getIncomingIndex() {
        return incomingIndex;
    }

    /** FrameLowering 指派后的 sp 相对偏移。 */
    public int getOffset() {
        if (offset == Integer.MIN_VALUE) {
            throw new IllegalStateException("frame object offset not assigned yet: " + this);
        }
        return offset;
    }

    public boolean hasOffset() {
        return offset != Integer.MIN_VALUE;
    }

    public void setOffset(int offset) {
        this.offset = offset;
    }

    @Override
    public String toString() {
        return kind + "[size=" + size + ", align=" + align
                + (offset == Integer.MIN_VALUE ? ", unassigned]" : ", offset=" + offset + "]");
    }
}