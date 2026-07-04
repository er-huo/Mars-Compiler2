package frontend.ir.type.derive;

import frontend.ir.type.Type;

import java.util.ArrayList;

public class ArrayType extends DeriveType {
    private int length = -1;

    public ArrayType(Type baseType) {
        super(baseType);
    }

    public ArrayType(Type baseType, int length) {
        super(baseType);
        this.length = length;
    }

    public Type getElementType() {
        return baseType;
    }

    public int getLength() {
        return length;
    }

    public boolean isComplete() {
        return length >= 0;
    }

    @Override
    public boolean isArray() {
        return true;
    }

    public int getDimension() {
        if (baseType instanceof ArrayType arrayType) {
            return arrayType.getDimension() + 1;
        }
        return 1;
    }

    public Type getBaseElementType() {
        Type type = baseType;
        while (type instanceof ArrayType arrayType) {
            type = arrayType.getElementType();
        }
        return type;
    }

    @Override
    public int getSizeOf() {
        if (!isComplete()) {
            return 0;
        }
        return length * baseType.getSizeOf();
    }

    @Override
    public int getAlignOf() {
        return baseType.getAlignOf();
    }

    @Override
    public Type decay() {
        return new PointerType(baseType);
    }

    @Override
    public String toString() {
        if (isComplete()) {
            return "[" + baseType + "*" + length + "]";
        }
        return "[" + baseType + "*0"  + "]";
    }
}
