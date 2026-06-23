package frontend.lexer;

import java.util.ArrayList;

public class TokenStream {
    private final ArrayList<Token> tokens = new ArrayList<>();
    private int last;
    private int index = 0;

    public void addToken(Token token) {
        tokens.add(token);
    }

    public Token curToken() {
        if (index >= tokens.size()) return null;
        return tokens.get(index);
    }

    public Token peek(int offset) {
        if (index + offset >= tokens.size()) return null;
        return tokens.get(index + offset);
    }

    public void nextToken() {
        index++;
    }

    public boolean isEnd() {
        return index >= tokens.size();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Token token: tokens) {
            sb.append(token);
            sb.append('\n');
        }
        return sb.toString();
    }

    public void store() {
        last = index;
    }

    public void rollBack() {
        index = last;
    }
}
