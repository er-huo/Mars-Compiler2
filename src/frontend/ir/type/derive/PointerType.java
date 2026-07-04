package frontend.ir.type.derive;

import frontend.ir.type.Type;

public class PointerType extends DeriveType {
    public PointerType(Type baseType) {
        super(baseType);
    }

    public Type getPointeeType() {
        return baseType;
    }

    public Type deref() {
        return baseType;
    }

    @Override
    public boolean isPointer() {
        return true;
    }

    @Override
    public int getSizeOf() {
        return 8;
    }

    @Override
    public int getAlignOf() {
        return 8;
    }

    @Override
    public String toString() {
        return baseType + "*";
    }
}
