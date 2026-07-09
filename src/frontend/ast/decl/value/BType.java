package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;

public class BType extends Node {

    public String getType() {
        return ((TokenNode) getComponent(0)).getName();
    }

    @Override
    public void parse() {
        addComponent(new TokenNode());
    }
}