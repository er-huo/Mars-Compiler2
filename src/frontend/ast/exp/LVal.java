package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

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

    public ArrayList<Exp> getExps() {
        ArrayList<Exp>exps = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof Exp exp) {
                exps.add(exp);
            }
        }
        return exps;
    }

    public String getIdent() {
        return ((Ident) getComponent(0)).getName();
    }
}
