package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.exp.Exp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class FuncRParams extends Node {
    @Override
    public void parse() {
        addComponent(new Exp());
        while (curTokenMatch(TokenType.COMMA)) {
            addComponent(new TokenNode());
            addComponent(new Exp());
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
}
