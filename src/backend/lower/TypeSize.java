package backend.lower;

import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;

public class TypeSize {
    public static int sizeOf(IrType type) {
        if (type.isPointer()) {
            return 8;
        }
        if (type instanceof IrArrayType arrayType) {
            return arrayType.getLen() * sizeOf(arrayType.getElementType());
        }
        // 标量统一槽宽，简化栈式分配。
        return 4;
    }
}