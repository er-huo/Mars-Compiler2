package frontend.ast.block;

import frontend.ast.Node;
import frontend.ast.exp.Cond;
import frontend.ast.exp.Exp;
import frontend.ast.exp.LVal;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class Stmt extends Node {
    @Override
    public void parse() {
        switch (tokenStream.curToken().getType()) {
            case IFTK -> parseIf();
            case WHILETK -> parseWhile();
            case BREAKTK -> parseBreak();
            case CONTINUETK -> parseContinue();
            case RETURNTK -> parseReturn();
            case LBRACE -> addComponent(new Block());
            case SEMICN -> addComponent(new TokenNode());
            default -> {
                if (!isExp()) {
                    addComponent(new LVal());
                    addComponent(new TokenNode());
                }
                addComponent(new Exp());
                addComponent(new TokenNode());
            }
        }
    }

    public void parseIf() {
        addComponent(new TokenNode());
        addComponent(new TokenNode());
        addComponent(new Cond());
        addComponent(new TokenNode());
        addComponent(new Stmt());
        if (curTokenMatch(TokenType.ELSETK)) {
            addComponent(new TokenNode());
            addComponent(new Stmt());
        }
    }

    public void parseWhile() {
        addComponent(new TokenNode());
        addComponent(new TokenNode());
        addComponent(new Cond());
        addComponent(new TokenNode());
        addComponent(new Stmt());
    }

    public void parseBreak() {
        addComponent(new TokenNode());
        addComponent(new TokenNode());
    }

    public void parseContinue() {
        addComponent(new TokenNode());
        addComponent(new TokenNode());
    }

    public void parseReturn() {
        addComponent(new TokenNode());
        if (!curTokenMatch(TokenType.SEMICN)) {
            addComponent(new Exp());
        }
        addComponent(new TokenNode());
    }

    public boolean isExp() {
        tokenStream.store();
        Exp exp = new Exp();
        exp.parse();
        boolean result = !curTokenMatch(TokenType.ASSIGN);
        tokenStream.rollBack();
        return result;
    }
}