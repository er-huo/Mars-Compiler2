package frontend.ast.block;

import frontend.ast.Node;
import frontend.ast.decl.value.Decl;
import frontend.lexer.TokenType;

public class BlockItem extends Node {
    @Override
    public void parse() {
        if (curTokenMatch(TokenType.CONSTTK) || curTokenMatch(TokenType.INTTK)
                || curTokenMatch(TokenType.FLOATTK)) {
            addComponent(new Decl());
        }
        else {
            addComponent(new Stmt());
        }
    }

    public boolean isDecl() {
        return getComponent(0) instanceof Decl;
    }

    public Decl getDecl() {
        return (Decl) getComponent(0);
    }

    public Stmt getStmt() {
        return (Stmt) getComponent(0);
    }
}
