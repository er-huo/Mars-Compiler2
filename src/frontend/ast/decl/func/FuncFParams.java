package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.exp.AddExp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class FuncFParams extends Node {
    @Override
    public void parse() {
        addComponent(new FuncFParam());
        while (curTokenMatch(TokenType.COMMA)) {
            addComponent(new TokenNode());
            addComponent(new FuncFParam());
        }
    }

    public ArrayList<FuncFParam> getFuncFParams() {
        ArrayList<FuncFParam> funcFParams = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof FuncFParam funcFParam) {
                funcFParams.add(funcFParam);
            }
        }
        return funcFParams;
    }
}
