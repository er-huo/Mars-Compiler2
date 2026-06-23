package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.ValueConst;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class PrimaryExp extends Node {
    @Override
    public void parse() {
        if (curTokenMatch(TokenType.LPARENT)) {
            addComponent(new TokenNode());
            addComponent(new Exp());
            addComponent(new TokenNode());
        }
        else if (curTokenMatch(TokenType.IDENT)) {
            addComponent(new LVal());
        }
        else {
            addComponent(new ValueConst());
        }
    }
}
