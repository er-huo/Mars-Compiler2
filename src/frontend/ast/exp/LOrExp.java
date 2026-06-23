package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class LOrExp extends Node {
    @Override
    public void parse() {
        addComponent(new LAndExp());
        while (curTokenMatch(TokenType.LOR)) {
            addComponent(new TokenNode());
            addComponent(new LAndExp());
        }
    }
}
