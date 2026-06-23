package frontend.ast.exp;

import frontend.ast.Node;
import frontend.lexer.TokenType;

public class UnaryExp extends Node {
    @Override
    public void parse() {
        while (curTokenMatch(TokenType.PLUS) || curTokenMatch(TokenType.MINUS)
                    || curTokenMatch(TokenType.NOT)) {
                addComponent(new UnaryOp());
        }
        addComponent(new UnaryExp2());
    }
}
