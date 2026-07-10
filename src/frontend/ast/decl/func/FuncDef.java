package frontend.ast.decl.func;

import frontend.ast.Node;
import frontend.ast.block.Block;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

import java.util.ArrayList;

public class FuncDef extends Node {
    @Override
    public void parse() {
        addComponent(new FuncType());
        addComponent(new Ident());
        addComponent(new TokenNode());
        if (!curTokenMatch(TokenType.RPARENT)) {
            addComponent(new FuncFParams());
        }
        addComponent(new TokenNode());
        addComponent(new Block());
    }

    public String getIdent() {
        return ((Ident) getComponent(1)).getName();
    }

    public ArrayList<FuncFParam> getFuncParams() {
        return components.size() == 6 ? ((FuncFParams) getComponent(3)).getFuncFParams() : new ArrayList<>();
    }

    public Block getBlock() {
        return (Block) getComponent(size() - 1);
    }
}