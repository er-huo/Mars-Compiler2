package midend.llvm.type.derived;

import midend.llvm.type.IrType;

import java.util.HashMap;
import java.util.Map;

public class DerivedTypeFactory {

    private static final Map<ArrayKey, IrArrayType> arrayTypes = new HashMap<>();
    private static final Map<IrType, IrPointerType> pointerTypes = new HashMap<>();

    private DerivedTypeFactory() {}

    public static IrArrayType getArrayType(IrType elementType, int len) {
        ArrayKey key = new ArrayKey(elementType, len);
        return arrayTypes.computeIfAbsent(key, _ -> new IrArrayType(elementType, len));
    }

    public static IrPointerType getPointerType(IrType referenceType) {
        return pointerTypes.computeIfAbsent(referenceType, IrPointerType::new);
    }

    private static final class ArrayKey {
        private final IrType elementType;
        private final int len;

        private ArrayKey(IrType elementType, int len) {
            this.elementType = elementType;
            this.len = len;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ArrayKey)) return false;
            ArrayKey other = (ArrayKey) o;
            return len == other.len && elementType.equals(other.elementType);
        }

        @Override
        public int hashCode() {
            return 31 * elementType.hashCode() + len;
        }
    }
}
