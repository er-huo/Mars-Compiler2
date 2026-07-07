package midend.llvm.type;

public abstract class IrType {

    public boolean isArray() {
        return false;
    }

    public boolean isInt() {
        return false;
    }

    public boolean isFloat() {
        return false;
    }
}
