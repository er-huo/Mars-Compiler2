package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;
import midend.visitor.ExpVisitor;

import java.util.ArrayList;

public class LAndExp extends Node {
    @Override
    public void parse() {
        addComponent(new EqExp());
        while (curTokenMatch(TokenType.LAND)) {
            addComponent(new TokenNode());
            addComponent(new EqExp());
        }
    }

    public ArrayList<EqExp> getEqExps() {
        ArrayList<EqExp> eqExps = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof EqExp eqExp) {
                eqExps.add(eqExp);
            }
        }
        return eqExps;
    }
}
