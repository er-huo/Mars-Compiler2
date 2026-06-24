package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class LVal extends Node {
    @Override
    public void parse() {
        addComponent(new Ident());
        while (curTokenMatch(TokenType.LBRACKET)) {
            addComponent(new TokenNode());
            addComponent(new Exp());
            addComponent(new TokenNode());
        }
    }
}
