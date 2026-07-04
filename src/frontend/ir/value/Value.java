package frontend.ir.value;

import frontend.ir.type.Type;

public class Value {
    private Type type;
    private String name;

    public Value() {
    }

    public Value(Type type, String name) {
        this.type = type;
        this.name = name;
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        if (name == null) {
            return "<unnamed value>";
        }
        return name;
    }
}
