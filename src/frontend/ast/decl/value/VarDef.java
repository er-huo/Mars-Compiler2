package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.exp.ConstExp;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class VarDef extends Node {
    @Override
    public void parse() {
        addComponent(new Ident());
        while (curTokenMatch(TokenType.LBRACKET)) {
            addComponent(new TokenNode());
            addComponent(new ConstExp());
            addComponent(new TokenNode());
        }
        if (curTokenMatch(TokenType.ASSIGN)) {
            addComponent(new TokenNode());
            addComponent(new InitVal());
        }
    }
}
