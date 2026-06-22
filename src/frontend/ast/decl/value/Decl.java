package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.lexer.TokenType;

public class Decl extends Node {

    @Override
    public void parse() {
        if (getCurType() == TokenType.CONSTTK) {
            addComponent(new ConstDecl());
        }
        else {
            addComponent(new VarDecl());
        }
    }
}
