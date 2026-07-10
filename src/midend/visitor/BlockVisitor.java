package midend.visitor;

import frontend.ast.block.Block;
import frontend.ast.block.BlockItem;

public class BlockVisitor {
    public static void visitBlock(Block block) {
        for (BlockItem blockItem: block.getBlockItems()) {
            visitBlockItem(blockItem);
        }
    }

    public static void visitBlockItem(BlockItem blockItem) {
        if (blockItem.isDecl()) {
            DeclVisitor.visitDecl(blockItem.getDecl());
        }
        else {
            StmtVisitor.visitStmt(blockItem.getStmt());
        }
    }
}
