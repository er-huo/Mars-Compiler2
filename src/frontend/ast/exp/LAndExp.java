package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class LAndExp extends Node {
    @Override
    public void parse() {
        addComponent(new EqExp());
        while (curTokenMatch(TokenType.LAND)) {
            addComponent(new TokenNode());
            addComponent(new EqExp());
        }
    }
}
