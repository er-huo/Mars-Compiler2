package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class LOrExp extends Node {
    @Override
    public void parse() {
        addComponent(new LAndExp());
        while (curTokenMatch(TokenType.LOR)) {
            addComponent(new TokenNode());
            addComponent(new LAndExp());
        }
    }

    public ArrayList<LAndExp> getLAndExps() {
        ArrayList<LAndExp> lAndExps = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof LAndExp lAndExp) {
                lAndExps.add(lAndExp);
            }
        }
        return lAndExps;
    }
}
