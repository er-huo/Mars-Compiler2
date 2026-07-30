package pass.analysis;

import midend.llvm.constant.IrConstant;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;

public final class ConstantMemory {

    private ConstantMemory() {
    }

    public static int scalarCount(IrType type) {
        int count = 1;
        IrType current = type;
        while (current instanceof IrArrayType array) {
            count *= array.getLen();
            current = array.getElementType();
        }
        return count;
    }

    public static IrConstant elementAt(IrConstant initializer, IrType type, int flat) {
        if (flat < 0) {
            return null;
        }
        IrConstant current = initializer;
        IrType currentType = type;
        int offset = flat;
        while (currentType instanceof IrArrayType array) {
            int perElement = scalarCount(array.getElementType());
            int index = offset / perElement;
            offset %= perElement;
            if (index >= array.getLen()) {
                return null;
            }
            if (!(current instanceof IrArrayValue values)
                    || index >= values.getValues().size()) {
                return zeroOf(array.getElementType());
            }
            current = values.getValues().get(index);
            currentType = array.getElementType();
        }
        return current;
    }

    private static IrConstant zeroOf(IrType type) {
        IrType current = type;
        while (current instanceof IrArrayType array) {
            current = array.getElementType();
        }
        return current.zero();
    }
}