package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class MulExp extends Node {
    @Override
    public void parse() {
        addComponent(new UnaryExp());
        while (curTokenMatch(TokenType.MUL) || curTokenMatch(TokenType.DIV)
                || curTokenMatch(TokenType.MOD)) {
            addComponent(new TokenNode());
            addComponent(new UnaryExp());
        }
    }
}
