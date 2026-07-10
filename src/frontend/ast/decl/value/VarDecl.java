package frontend.ast.decl.value;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class VarDecl extends Node {
    @Override
    public void parse() {
        addComponent(new BType());
        addComponent(new VarDef());
        while (curTokenMatch(TokenType.COMMA)) {
            addComponent(new TokenNode());
            addComponent(new VarDef());
        }
        addComponent(new TokenNode());
    }

    public ArrayList<VarDef> getVarDefs() {
        ArrayList<VarDef> varDefs = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof VarDef varDef) {
                varDefs.add(varDef);
            }
        }
        return varDefs;
    }
}
