package midend.visitor;

import frontend.ast.block.Block;
import frontend.ast.block.Stmt;
import frontend.ast.exp.Cond;
import frontend.ast.exp.Exp;
import frontend.ast.exp.LVal;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrBlock;
import midend.llvm.type.basic.IrIntType;
import midend.llvm.type.derived.IrPointerType;
import midend.symbol.SymbolManager;

public class StmtVisitor {
    public static void visitStmt(Stmt stmt) {
        switch (stmt.getType()) {
            case BLOCK_STMT -> visitBlockStmt(stmt);
            case LVAL_STMT -> visitLValStmt(stmt);
            case EXP_STMT -> visitExpStmt(stmt);
            case IF_STMT -> visitIfStmt(stmt);
            case WHILE_STMT -> visitWhileStmt(stmt);
            case CONTINUE_STMT -> visitContinueStmt();
            case BREAK_STMT -> visitBreakStmt();
            case RETURN_STMT -> visitReturnStmt(stmt);
            default -> {}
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

        value = ExpVisitor.toTargetType(value, ((IrPointerType) addr.getType()).getReferenceType());
        IrBuilder.generateStoreInstr(addr, value);
    }

    public static void visitExpStmt(Stmt stmt) {
        ExpVisitor.visitExp((Exp) stmt.getComponent(0));
    }

    public static void visitIfStmt(Stmt stmt) {
        Cond cond = (Cond) stmt.getComponent(2);
        Stmt stmt1 = (Stmt) stmt.getComponent(4);
        IrBlock ifBlock = IrBuilder.generateBlock();

        if (stmt.size() != 5) {
            IrBlock elseBlock = IrBuilder.generateBlock();
            ExpVisitor.visitCond(cond, ifBlock, elseBlock);

            IrBuilder.setCurBlock(ifBlock);
            visitStmt(stmt1);

            IrBlock followBlock = IrBuilder.generateBlock();
            IrBuilder.generateJumpInstr(followBlock);

            Stmt stmt2 = (Stmt) stmt.getComponent(6);
            IrBuilder.setCurBlock(elseBlock);
            visitStmt(stmt2);
            IrBuilder.generateJumpInstr(followBlock);

            IrBuilder.setCurBlock(followBlock);
        }
        else {
            IrBlock followBlock = IrBuilder.generateBlock();
            ExpVisitor.visitCond(cond, ifBlock, followBlock);

            IrBuilder.setCurBlock(ifBlock);
            visitStmt(stmt1);
            IrBuilder.generateJumpInstr(followBlock);

            IrBuilder.setCurBlock(followBlock);
        }
    }

    public static void visitWhileStmt(Stmt stmt) {
        Cond cond = (Cond) stmt.getComponent(2);
        Stmt stmt1 = (Stmt) stmt.getComponent(4);

        IrBlock beginBlock = IrBuilder.generateBlock();
        IrBuilder.generateJumpInstr(beginBlock);
        IrBuilder.setCurBlock(beginBlock);

        IrBlock whileBlock = IrBuilder.generateBlock();
        IrBlock followBlock = IrBuilder.generateBlock();
        ExpVisitor.visitCond(cond, whileBlock, followBlock);

        IrBuilder.setCurBlock(whileBlock);
        IrBuilder.pushContinueStk(beginBlock);
        IrBuilder.pushBreakStk(followBlock);
        visitStmt(stmt1);
        IrBuilder.popContinueStk();
        IrBuilder.popBreakStk();
        IrBuilder.generateJumpInstr(beginBlock);

        IrBuilder.setCurBlock(followBlock);
    }

    public static void  visitContinueStmt() {
        IrBuilder.generateJumpInstr(IrBuilder.getTopContinueBlock());
    }

    public static void visitBreakStmt() {
        IrBuilder.generateJumpInstr(IrBuilder.getTopBreakBlock());
    }

    public static void visitReturnStmt(Stmt stmt) {
        if (stmt.size() == 1) {
            IrBuilder.generateRetInst(null);
        }
        else {
            Exp exp = (Exp) stmt.getComponent(1);
            IrBuilder.generateRetInst(ExpVisitor.toTargetType(ExpVisitor.visitExp(exp), IrBuilder.getCurFunction().getType()));
        }
    }
}