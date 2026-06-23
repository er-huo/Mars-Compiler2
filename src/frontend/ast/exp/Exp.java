package frontend.ast.exp;

import frontend.ast.Node;

public class Exp extends Node {
    @Override
    public void parse() {
        addComponent(new AddExp());
    }
}
