package frontend.ir.type.basic;

import frontend.ir.type.Type;

public abstract class BasicType extends Type {
    @Override
    public boolean isBasic() {
        return true;
    }

    public static BasicType getCommonType(Type lhs, Type rhs) {
        if (lhs == null || rhs == null) {
            return null;
        }
        if (!lhs.isArithmetic() || !rhs.isArithmetic()) {
            return null;
        }
        if (lhs.isFloat() || rhs.isFloat()) {
            return new FloatType();
        }
        if (lhs.isInt() || rhs.isInt()) {
            return new IntType();
        }
        return new BoolType();
    }
}
