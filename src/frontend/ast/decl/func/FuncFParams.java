package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class FuncFParams extends Node {
    @Override
    public void parse() {
        addComponent(new FuncFParam());
        while (getCurType() == TokenType.COMMA) {
            addComponent(new TokenNode());
            addComponent(new FuncFParam());
        }
    }
}
