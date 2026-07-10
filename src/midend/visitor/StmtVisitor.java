package midend.visitor;

import frontend.ast.block.Block;
import frontend.ast.block.Stmt;
import frontend.ast.exp.Exp;
import frontend.ast.exp.LVal;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.type.basic.IrIntType;
import midend.llvm.type.derived.IrPointerType;
import midend.symbol.SymbolManager;

public class StmtVisitor {
    public static void visitStmt(Stmt stmt) {
        switch (stmt.getType()) {
            case BLOCK_STMT -> visitBlockStmt(stmt);
            case LVAL_STMT -> visitLValStmt(stmt);
            case EXP_STMT -> visitExpStmt(stmt);
            case WHILE_STMT -> visitWhileStmt(stmt);
            case CONTINUE_STMT -> visitContinueStmt(stmt);
            case BREAK_STMT -> visitBreakStmt(stmt);
            case RETURN_STMT -> visitReturnStmt(stmt);
        }
    }

    public static void visitBlockStmt(Stmt stmt) {
        SymbolManager.stepIntoChildTable();
        BlockVisitor.visitBlock((Block) stmt.getComponent(0));
        SymbolManager.backToFather();
    }

    public static void visitLValStmt(Stmt stmt) {
        LVal lVal = (LVal) stmt.getComponent(0);
        Exp exp = ((Exp) stmt.getComponent(2));

        IrValue addr = ExpVisitor.visitLVal(lVal, true);
        IrValue value = ExpVisitor.visitExp(exp);

        System.out.println(((IrPointerType) addr.getType()).getReferenceType());
        value = ExpVisitor.toTargetType(value, ((IrPointerType) addr.getType()).getReferenceType());
        IrBuilder.generateStoreInstr(addr, value);
    }

    public static void visitExpStmt(Stmt stmt) {

    }

    public static void visitWhileStmt(Stmt stmt) {

    }

    public static void  visitContinueStmt(Stmt stmt) {

    }

    public static void visitBreakStmt(Stmt stmt) {

    }

    public static void visitReturnStmt(Stmt stmt) {

    }
}