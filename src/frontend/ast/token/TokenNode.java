package frontend.ast.token;

import frontend.ast.Node;
import frontend.lexer.Token;
import frontend.lexer.TokenType;

public class TokenNode extends Node {
    protected Token token;

    public void parse() {
        token = tokenStream.curToken();
        tokenStream.nextToken();
    }

    public String getName() {
        return token.getName();
    }

    public TokenType getType() {
        return token.getType();
    }

    public int getLineId() {
        return token.getLineId();
    }

    @Override
    public String toString() {
        return token.toString() + '\n';
    }
}
