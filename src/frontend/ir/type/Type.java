package frontend.ir.type;

import java.util.HashSet;
import java.util.Objects;

public abstract class Type {
    private final HashSet<QType> qTypes = new HashSet<>();

    public abstract int getSizeOf();

    public abstract int getAlignOf();

    public boolean isBasic() {
        return false;
    }

    public boolean isInt() {
        return false;
    }

    public boolean isFloat() {
        return false;
    }

    public boolean isChar() {
        return false;
    }

    public boolean isBool() {
        return false;
    }

    public boolean isVoid() {
        return false;
    }

    public boolean isArray() {
        return false;
    }

    public boolean isPointer() {
        return false;
    }

    public boolean isFunction() {
        return false;
    }

    public boolean isScalar() {
        return isArithmetic() || isPointer();
    }

    public boolean isArithmetic() {
        return isInt() || isFloat() || isChar() || isBool();
    }

    public Type decay() {
        return this;
    }

    public boolean sameIgnoreQualifier(Type other) {
        if (other == null) {
            return false;
        }
        if (getClass() != other.getClass()) {
            return false;
        }
        return toString().equals(other.toString());
    }

    public boolean canAssignFrom(Type rhs) {
        if (rhs == null) {
            return false;
        }
        if (isArray() || isFunction() || isVoid()) {
            return false;
        }
        Type rhsType = rhs.decay();
        if (sameIgnoreQualifier(rhsType)) {
            return true;
        }
        if (isFloat() && (rhsType.isFloat() || rhsType.isInt() || rhsType.isChar() || rhsType.isBool())) {
            return true;
        }
        if (isInt()) {
            return rhsType.isChar() || rhsType.isBool();
        }
        if (isBool()) {
            return rhsType.isBool() || rhsType.isInt() || rhsType.isChar();
        }
        return isChar() && rhsType.isBool();
    }

    public boolean isConst() {
        return hasQType(QType.CONST);
    }

    public boolean isStatic() {
        return hasQType(QType.STATIC);
    }

    public void addQType(QType q) {
        if (q != null) {
            qTypes.add(q);
        }
    }

    public void removeQType(QType q) {
        qTypes.remove(q);
    }

    public boolean hasQType(QType q) {
        return qTypes.contains(q);
    }

    public HashSet<QType> getQTypes() {
        return new HashSet<>(qTypes);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Type)) {
            return false;
        }
        Type other = (Type) o;
        return sameIgnoreQualifier(other) && qTypes.equals(other.qTypes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getClass(), toString(), qTypes);
    }

    public enum QType {
        STATIC,
        CONST,
    }
}
