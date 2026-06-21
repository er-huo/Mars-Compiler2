package frontend.lexer;

public class Token {
    private final String name;
    private final TokenType type;
    private final int lineId;

    public Token(String name, TokenType type, int lineId) {
        this.name = name;
        this.type = type;
        this.lineId = lineId;
    }

    public String getName() {
        return name;
    }

    public TokenType getType() {
        return type;
    }

    public int getLineId() {
        return lineId;
    }

    @Override
    public String toString() {
        return name + " " + type + " " + lineId;
    }
}
