package frontend.ast.exp;

import frontend.ast.Node;

public class Cond extends Node {

    @Override
    public void parse() {
        addComponent(new LOrExp());
    }
}
