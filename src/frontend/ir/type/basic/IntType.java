package frontend.ir.type.basic;

public class IntType extends BasicType {
    @Override
    public int getSizeOf() {
        return 4;
    }

    @Override
    public int getAlignOf() {
        return 4;
    }

    @Override
    public boolean isInt() {
        return true;
    }

    @Override
    public String toString() {
        return "int";
    }
}
