package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class VarDecl extends Node {
    @Override
    public void parse() {
        addComponent(new BType());
        addComponent(new VarDef());
        while (getCurType() == TokenType.COMMA) {
            addComponent(new TokenNode());
            addComponent(new VarDef());
        }
        addComponent(new TokenNode());
    }
}
