package midend.visitor;

import frontend.ast.block.Stmt;

public class StmtVisitor {
    public static void visitStmt(Stmt stmt) {
        switch (stmt.getType()) {
            case IF:
                visitIf(stmt);
            case WHILE:
                visitWhile(stmt);
            case BREAK:
                visitBreak(stmt);
            case CONTINUE:
                visitContinue(stmt);
            case RETURN:
                visitReturn(stmt);
            case SEMICN:
                visitSemicn(stmt);
            case EXP:
                visitExp(stmt);
            case LVAL:
                visitLval(stmt);
            default:
                throw new IllegalArgumentException("Unknown statement type: " + stmt.getType());
        }
    }

    public static void visitIf(Stmt stmt) {
    }

    public static void visitWhile(Stmt stmt) {
    }

    public static void visitBreak(Stmt stmt) {
    }

    public static void visitContinue(Stmt stmt) {
    }

    public static void visitReturn(Stmt stmt) {
    }

    public static void visitSemicn(Stmt stmt) {
    }

    public static void visitExp(Stmt stmt) {
    }

    public static void visitLval(Stmt stmt) {

    }
}