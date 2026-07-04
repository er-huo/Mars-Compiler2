package frontend.ir.type.derive;

import frontend.ir.type.Type;

public abstract class DeriveType extends Type {
    protected final Type baseType;

    protected DeriveType(Type baseType) {
        this.baseType = baseType;
    }

    public Type getBaseType() {
        return baseType;
    }

    public Type getRootBaseType() {
        Type type = baseType;
        while (type instanceof DeriveType deriveType) {
            type = deriveType.getBaseType();
        }
        return type;
    }
}
