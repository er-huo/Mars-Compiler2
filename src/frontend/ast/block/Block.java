package frontend.ast.block;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class Block extends Node {
    @Override
    public void parse() {
        addComponent(new TokenNode());
        while (!curTokenMatch(TokenType.RBRACE)) {
            addComponent(new BlockItem());
        }
        addComponent(new TokenNode());
    }
}
