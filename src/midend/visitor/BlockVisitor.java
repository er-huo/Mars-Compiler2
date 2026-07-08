package midend.visitor;

import frontend.ast.block.Block;
import frontend.ast.block.BlockItem;
import frontend.ast.block.Stmt;
import frontend.ast.decl.value.Decl;
import midend.llvm.frame.IrBlock;

public class BlockVisitor {
    private static IrBlock curBlock = null;

    public static void visitBlock(Block block) {
        for (BlockItem blockItem : block.getBlockItems()) {
            visitBlockItem(blockItem);
        }
    }

    public static void visitBlockItem(BlockItem blockItem) {
        if (blockItem.getComponent(0) instanceof Decl decl) {
            DeclVisitor.visitDecl(decl);
        } else if (blockItem.getComponent(0) instanceof Stmt stmt) {
            StmtVisitor.visitStmt(stmt);
        } else {
            throw new RuntimeException("Unknown Block Item Type!!!");
        }
    }

    public static IrBlock getCurBlock() {
        return curBlock;
    }

    public static void setCurBlock(IrBlock irBlock) {
        curBlock = irBlock;
    }
}
