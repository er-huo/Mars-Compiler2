package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.exp.ConstExp;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class ConstDef extends Node {
    @Override
    public void parse() {
        addComponent(new Ident());
        while (curTokenMatch(TokenType.LBRACKET)) {
            addComponent(new TokenNode());
            addComponent(new ConstExp());
            addComponent(new TokenNode());
        }
        addComponent(new TokenNode());
        addComponent(new ConstInitVal());
    }

    public String getIdent() {
        return ((Ident) getComponent(0)).getName();
    }

    public ArrayList<ConstExp> getConstExps() {
        ArrayList<ConstExp> constExps = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof ConstExp constExp) {
                constExps.add(constExp);
            }
        }
        return constExps;
    }

    public ConstInitVal getConstInitVal() {
        return (ConstInitVal) components.get(size() - 1);
    }
}