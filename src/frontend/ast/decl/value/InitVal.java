package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.exp.Exp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class InitVal extends Node {
    @Override
    public void parse() {
        if (curTokenMatch(TokenType.LBRACE)) {
            addComponent(new TokenNode());
            if (!curTokenMatch(TokenType.RBRACE)) {
                addComponent(new InitVal());
                while (curTokenMatch(TokenType.COMMA)) {
                    addComponent(new TokenNode());
                    addComponent(new InitVal());
                }
            }
            addComponent(new TokenNode());
        }
        else {
            addComponent(new Exp());
        }
    }

    public boolean isExp() {
        return size() == 1;
    }

    public ArrayList<InitVal> getInitVals() {
        ArrayList<InitVal> initVals = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof InitVal initVal) {
                initVals.add(initVal);
            }
        }
        return initVals;
    }

    public Exp getExp() {
        return (Exp) getComponent(size() - 1);
    }
}
