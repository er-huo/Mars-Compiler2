package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.decl.func.FuncRParams;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class UnaryExp2 extends Node {
    @Override
    public void parse() {
        if (curTokenMatch(TokenType.IDENT) &&
                tokenStream.peek(1).getType() == TokenType.LPARENT) {
            addComponent(new Ident());
            addComponent(new TokenNode());
            if (!curTokenMatch(TokenType.RPARENT)) {
                addComponent(new FuncRParams());
            }
            addComponent(new TokenNode());
        }
        else {
            addComponent(new PrimaryExp());
        }
    }
}
