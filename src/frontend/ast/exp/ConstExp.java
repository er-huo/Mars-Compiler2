package frontend.ast.exp;

import frontend.ast.Node;

public class ConstExp extends Node {
    @Override
    public void parse() {
        addComponent(new AddExp());
    }
}
