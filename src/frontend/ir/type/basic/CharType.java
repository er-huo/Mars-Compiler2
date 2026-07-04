package frontend.ir.type.basic;

public class CharType extends BasicType {
    @Override
    public int getSizeOf() {
        return 1;
    }

    @Override
    public int getAlignOf() {
        return 1;
    }

    @Override
    public boolean isChar() {
        return true;
    }

    @Override
    public String toString() {
        return "char";
    }
}
