package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class ConstDecl extends Node {

    @Override
    public void parse() {
        addComponent(new TokenNode());
        addComponent(new BType());
        addComponent(new ConstDef());
        while (getCurType() == TokenType.COMMA) {
            addComponent(new TokenNode());
            addComponent(new ConstDef());
        }
        addComponent(new TokenNode());
    }
}
