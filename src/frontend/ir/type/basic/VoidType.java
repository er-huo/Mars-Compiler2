package frontend.ir.type.basic;

public class VoidType extends BasicType {
    @Override
    public int getSizeOf() {
        return 0;
    }

    @Override
    public int getAlignOf() {
        return 1;
    }

    @Override
    public boolean isVoid() {
        return true;
    }

    @Override
    public String toString() {
        return "void";
    }
}
