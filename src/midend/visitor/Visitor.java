package midend.visitor;

import frontend.ast.CompUnit;
import frontend.ast.Node;
import frontend.ast.decl.func.FuncDef;
import frontend.ast.decl.value.Decl;

public class Visitor {
    public static void visit(CompUnit compUnit) {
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
