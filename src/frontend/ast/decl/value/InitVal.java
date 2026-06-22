package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.exp.Exp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class InitVal extends Node {
    @Override
    public void parse() {
        if (getCurType() == TokenType.LBRACE) {
            addComponent(new TokenNode());
            if (getCurType() != TokenType.RBRACE) {
                addComponent(new InitVal());
                while (getCurType() == TokenType.COMMA) {
                    addComponent(new TokenNode());
                    addComponent(new InitVal());
                }
            }
            addComponent(new TokenNode());
        }
        else {
            addComponent(new Exp());
        }
    }
}
