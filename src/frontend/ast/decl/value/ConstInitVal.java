package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.exp.ConstExp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class ConstInitVal extends Node {
    @Override
    public void parse() {
        if (getCurType() == TokenType.LBRACE) {
            addComponent(new TokenNode());
            if (getCurType() != TokenType.RBRACE) {
                addComponent(new ConstInitVal());
                while (getCurType() == TokenType.COMMA) {
                    addComponent(new TokenNode());
                    addComponent(new ConstInitVal());
                }
            }
            addComponent(new TokenNode());
        }
        else {
            addComponent(new ConstExp());
        }
    }
}
