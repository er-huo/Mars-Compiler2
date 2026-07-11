package frontend.ast.block;

import frontend.ast.Node;
import frontend.ast.exp.Cond;
import frontend.ast.exp.Exp;
import frontend.ast.exp.LVal;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;

public class Stmt extends Node {
    private StmtType type;

    @Override
    public void parse() {
        switch (tokenStream.curToken().getType()) {
            case IFTK -> parseIf();
            case WHILETK -> parseWhile();
            case BREAKTK -> parseBreak();
            case CONTINUETK -> parseContinue();
            case RETURNTK -> parseReturn();
            case SEMICN -> {
                addComponent(new TokenNode());
                type = StmtType.SKIP_STMT;
            }
            case LBRACE -> {
                addComponent(new Block());
                type = StmtType.BLOCK_STMT;
            }
            default -> {
                if (!isExp()) {
                    addComponent(new LVal());
                    addComponent(new TokenNode());
                    type = StmtType.LVAL_STMT;
                }
                else {
                    type = StmtType.EXP_STMT;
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
        type = StmtType.IF_STMT;
    }

    public void parseWhile() {
        addComponent(new TokenNode());
        addComponent(new TokenNode());
        addComponent(new Cond());
        addComponent(new TokenNode());
        addComponent(new Stmt());
        type = StmtType.WHILE_STMT;
    }

    public void parseBreak() {
        addComponent(new TokenNode());
        addComponent(new TokenNode());
        type = StmtType.BREAK_STMT;
    }

    public void parseContinue() {
        addComponent(new TokenNode());
        addComponent(new TokenNode());
        type = StmtType.CONTINUE_STMT;
    }

    public void parseReturn() {
        addComponent(new TokenNode());
        if (!curTokenMatch(TokenType.SEMICN)) {
            addComponent(new Exp());
        }
        addComponent(new TokenNode());
        type = StmtType.RETURN_STMT;
    }

    public boolean isExp() {
        tokenStream.store();
        Exp exp = new Exp();
        exp.parse();
        boolean result = !curTokenMatch(TokenType.ASSIGN);
        tokenStream.rollBack();
        return result;
    }

    public StmtType getType() {
        return type;
    }

    public enum StmtType {
        BLOCK_STMT,
        LVAL_STMT,
        IF_STMT,
        WHILE_STMT,
        BREAK_STMT,
        CONTINUE_STMT,
        RETURN_STMT,
        EXP_STMT,
        SKIP_STMT
    }
}