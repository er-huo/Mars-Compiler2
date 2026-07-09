package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;

public class FuncType extends Node {

    @Override
    public void parse() {
        addComponent(new TokenNode());
    }

    public String getType() {
        return ((TokenNode) getComponent(0)).getName();
    }
}
