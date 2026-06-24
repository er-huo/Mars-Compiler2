package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class RelExp extends Node {
    @Override
    public void parse() {
        addComponent(new AddExp());
        while (curTokenMatch(TokenType.LE) || curTokenMatch(TokenType.LT)
                || curTokenMatch(TokenType.GE) || curTokenMatch(TokenType.GT)) {
            addComponent(new TokenNode());
            addComponent(new AddExp());
        }
    }
}
