package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class AddExp extends Node {
    @Override
    public void parse() {
        addComponent(new MulExp());
        while (curTokenMatch(TokenType.PLUS) || curTokenMatch(TokenType.MINUS)) {
            addComponent(new TokenNode());
            addComponent(new MulExp());
        }
    }
}
