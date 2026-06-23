package frontend.ast.exp;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;

public class UnaryOp extends Node {

    @Override
    public void parse() {
        addComponent(new TokenNode());
    }
}
