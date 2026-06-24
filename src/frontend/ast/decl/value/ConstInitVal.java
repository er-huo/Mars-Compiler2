package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.exp.ConstExp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class ConstInitVal extends Node {
    @Override
    public void parse() {
        if (curTokenMatch(TokenType.LBRACE)) {
            addComponent(new TokenNode());
            if (!curTokenMatch(TokenType.RBRACE)) {
                addComponent(new ConstInitVal());
                while (curTokenMatch(TokenType.COMMA)) {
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
