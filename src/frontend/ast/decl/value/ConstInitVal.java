package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.exp.ConstExp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class ConstInitVal extends Node {
    @Override
    public void parse() {
        if (curTokenMatch(TokenType.LBRACE)) {
            addComponent(new TokenNode());
            if (!curTokenMatch(TokenType.RBRACE)) {
                addComponent(new ConstInitVal());
                while (curTokenMatch(TokenType.COMMA)) {
                    addComponent(new TokenNode());
                    addComponent(new ConstInitVal());
                }
            }
            addComponent(new TokenNode());
        }
        else {
            addComponent(new ConstExp());
        }
    }

    public boolean isConstExp() {
        return size() == 1;
    }

    public ConstExp getConstExp() {
        return (ConstExp) getComponent(0);
    }

    public ArrayList<ConstInitVal> getConstInitVals() {
        ArrayList<ConstInitVal> constInitVals = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof ConstInitVal constInitVal) {
                constInitVals.add(constInitVal);
            }
        }
        return constInitVals;
    }
}
