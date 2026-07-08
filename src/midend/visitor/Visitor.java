package midend.visitor;

import frontend.ast.CompUnit;
import frontend.ast.Node;
import frontend.ast.decl.func.FuncDef;
import frontend.ast.decl.value.Decl;
import midend.llvm.frame.IrModule;
import midend.symbol.SymbolManager;

public class Visitor {
    private static IrModule irModule;

    public static void visit(CompUnit compUnit) {
        SymbolManager.setCurSymbolTable(irModule.getGlobalTable());
        SymbolManager.setGlobalSymbolTable(irModule.getGlobalTable());

        for (Node node: compUnit.getComponents()) {
            if (node instanceof Decl) {
                DeclVisitor.visitDecl((Decl) node);
            }
            else {
                FuncVisitor.visitFunc((FuncDef) node);
            }
        }
    }

    public static IrModule getIrModule() {
        return irModule;
    }

    public static void setIrModule(IrModule module) {
        irModule = module;
    }
}
