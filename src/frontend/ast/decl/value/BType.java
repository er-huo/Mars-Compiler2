package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;

public class BType extends Node {

    @Override
    public void parse() {
        addComponent(new TokenNode());
    }
}