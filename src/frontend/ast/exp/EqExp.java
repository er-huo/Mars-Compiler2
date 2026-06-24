package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class EqExp extends Node {
    @Override
    public void parse() {
        addComponent(new RelExp());
        while (curTokenMatch(TokenType.EQ) || curTokenMatch(TokenType.NE)) {
            addComponent(new TokenNode());
            addComponent(new RelExp());
        }
    }
}
