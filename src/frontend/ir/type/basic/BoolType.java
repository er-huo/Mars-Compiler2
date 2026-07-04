package frontend.ir.type.basic;

public class BoolType extends BasicType {
    @Override
    public int getSizeOf() {
        return 1;
    }

    @Override
    public int getAlignOf() {
        return 1;
    }

    @Override
    public boolean isBool() {
        return true;
    }

    @Override
    public String toString() {
        return "bool";
    }
}
