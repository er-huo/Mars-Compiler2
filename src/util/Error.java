package util;

public class Error {
    private final String info;
    private final Type type;
    private final int line;

    public Error(Type type, String info, int line) {
        this.info = info;
        this.type = type;
        this.line = line;
    }

    public String getInfo() {
        return info;
    }

    public Type getType() {
        return type;
    }

    public int getLine() {
        return line;
    }

    @Override
    public String toString() {
        return "Error " + type.name() + "[line: " + line + " ]:" + info;
    }

    public enum Type {
        error_a,
    }
}
