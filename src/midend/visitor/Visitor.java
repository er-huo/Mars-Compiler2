package midend.visitor;

import frontend.ast.CompUnit;
import frontend.ast.Node;
import frontend.ast.decl.func.FuncDef;
import frontend.ast.decl.value.Decl;
import midend.llvm.frame.LibFunction;

public class Visitor {
    public static void visit(CompUnit compUnit) {
        LibFunction.registerAll();
        for (Node node: compUnit.getComponents()) {
            if (node instanceof Decl) {
                DeclVisitor.visitDecl((Decl) node);
            }
            else {
                FuncVisitor.visitFunc((FuncDef) node);
            }
        }
    }
}
