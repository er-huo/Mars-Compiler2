package frontend.ast.token;

import frontend.ast.Node;
import frontend.lexer.Token;

public class TokenNode extends Node {
    protected Token token;

    public void parse() {
        token = tokenStream.curToken();
        tokenStream.nextToken();
    }

    @Override
    public String toString() {
        return token.toString() + '\n';
    }
}
