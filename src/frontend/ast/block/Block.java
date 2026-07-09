package frontend.ast.block;

import frontend.ast.Node;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class Block extends Node {
    @Override
    public void parse() {
        addComponent(new TokenNode());
        while (!curTokenMatch(TokenType.RBRACE)) {
            addComponent(new BlockItem());
        }
        addComponent(new TokenNode());
    }

    public ArrayList<BlockItem> getBlockItems() {
        ArrayList<BlockItem> blockItems = new ArrayList<>();
        for (Node node: components) {
            if (node instanceof BlockItem blockItem) {
                blockItems.add(blockItem);
            }
        }
        return blockItems;
    }
}
