package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class ConstDecl extends Node {

    @Override
    public void parse() {
        addComponent(new TokenNode());
        addComponent(new BType());
        addComponent(new ConstDef());
        while (curTokenMatch(TokenType.COMMA)) {
            addComponent(new TokenNode());
            addComponent(new ConstDef());
        }
        addComponent(new TokenNode());
    }

    public ArrayList<ConstDef> getConstDefs() {
        ArrayList<ConstDef> constDefs = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof ConstDef constDef) {
                constDefs.add(constDef);
            }
        }
        return constDefs;
    }
}
