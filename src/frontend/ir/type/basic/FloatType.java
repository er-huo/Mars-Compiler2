package frontend.ir.type.basic;

public class FloatType extends BasicType {
    @Override
    public int getSizeOf() {
        return 4;
    }

    @Override
    public int getAlignOf() {
        return 4;
    }

    @Override
    public boolean isFloat() {
        return true;
    }

    @Override
    public String toString() {
        return "float";
    }
}
