package backend;

import midend.llvm.IrValue;

import java.util.HashMap;

public class StackFrame {
    private final HashMap<IrValue, Integer> offsetMap = new HashMap<>();
    private int size = 0;

    public int allocate(IrValue value, int bytes) {
        int offset = alignTo(size, alignOf(bytes));
        offsetMap.put(value, offset);
        size = offset + bytes;
        return offset;
    }

    public int allocateAnonymous(int bytes) {
        int offset = alignTo(size, alignOf(bytes));
        size = offset + bytes;
        return offset;
    }

    private static int alignOf(int bytes) {
        return bytes >= 8 ? 8 : 4;
    }

    private static int alignTo(int value, int align) {
        return (value + align - 1) / align * align;
    }

    public Integer getOffset(IrValue value) {
        return offsetMap.get(value);
    }

    public int getAlignedSize() {
        return (size + 15) / 16 * 16;
    }
}