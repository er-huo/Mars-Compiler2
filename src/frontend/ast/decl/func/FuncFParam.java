package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.decl.value.BType;
import frontend.ast.exp.Exp;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class FuncFParam extends Node {
    @Override
    public void parse() {
        addComponent(new BType());
        addComponent(new Ident());
        if (getCurType() == TokenType.LBRACKET) {
            addComponent(new TokenNode());
            addComponent(new TokenNode());
            while (getCurType() == TokenType.LBRACKET) {
                addComponent(new TokenNode());
                addComponent(new Exp());
                addComponent(new TokenNode());
            }
        }
    }
}
