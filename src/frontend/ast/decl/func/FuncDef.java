package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.block.Block;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class FuncDef extends Node {
    @Override
    public void parse() {
        addComponent(new FuncType());
        addComponent(new Ident());
        addComponent(new TokenNode());
        if (getCurType() != TokenType.RPARENT) {
            addComponent(new FuncFParams());
        }
        addComponent(new TokenNode());
        addComponent(new Block());
    }
}
