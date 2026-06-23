package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.exp.Exp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class FuncRParams extends Node {
    @Override
    public void parse() {
        addComponent(new Exp());
        while (curTokenMatch(TokenType.COMMA)) {
            addComponent(new TokenNode());
            addComponent(new Exp());
        }
    }
}
