package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.decl.value.BType;
import frontend.ast.exp.Exp;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class FuncFParam extends Node {
    @Override
    public void parse() {
        addComponent(new BType());
        addComponent(new Ident());
        if (curTokenMatch(TokenType.LBRACKET)) {
            addComponent(new TokenNode());
            addComponent(new TokenNode());
            while (curTokenMatch(TokenType.LBRACKET)) {
                addComponent(new TokenNode());
                addComponent(new Exp());
                addComponent(new TokenNode());
            }
        }
    }

    public ArrayList<Exp> getExps() {
        ArrayList<Exp> exps = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof Exp exp) {
                exps.add(exp);
            }
        }
        return exps;
    }

    public boolean isPointer() {
        return size() != 2;
    }
}
