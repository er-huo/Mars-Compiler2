package midend.visitor;

import frontend.ast.Node;
import frontend.ast.block.Block;
import frontend.ast.decl.func.FuncDef;
import frontend.ast.decl.func.FuncFParam;
import frontend.ast.decl.func.FuncFParams;
import frontend.ast.decl.func.FuncType;
import frontend.ast.decl.value.BType;
import frontend.ast.exp.ConstExp;
import frontend.ast.exp.Exp;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrFunction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.llvm.type.basic.IrIntType;
import midend.llvm.type.derived.IrPointerType;
import midend.symbol.Symbol;
import midend.symbol.SymbolManager;
import midend.symbol.SymbolTable;

import java.util.ArrayList;
import java.util.Formattable;

public class FuncVisitor {
    public static void visitFunc(FuncDef funcDef) {
        IrType irType = visitFuncType((FuncType) funcDef.getComponent(0));
        String ident = ((Ident) funcDef.getComponent(1)).getName();

        SymbolManager.generateSymbolTable();
        ArrayList<IrArgument> irArguments = visitArguments(funcDef.getFParams());
        Symbol funcSymbol = new Symbol(ident, irType, Symbol.AddressType.FC);
        for (IrArgument irArgument : irArguments) {
            ((IrFunction) funcSymbol.getAddress()).addArgument(irArgument);
        }
        BlockVisitor.visitBlock(funcDef.getBlock());
        SymbolManager.backToFather();
        SymbolManager.addSymbol(funcSymbol);
    }

    public static IrType visitFuncType(FuncType funcType) {
        return switch (((TokenNode) funcType.getComponent(0)).getName()) {
            case "int" ->
                IrTypeFactory.getIntType();
            case "float" ->
                IrTypeFactory.getFloatType();
            case "void" ->
                IrTypeFactory.getVoidType();
            default ->
                    throw new IllegalStateException("Unexpected value: " + ((TokenNode) funcType.getComponent(0)).getName());
        };
    }

    public static ArrayList<IrArgument> visitArguments(FuncFParams funcFParams) {
        ArrayList<IrArgument> arguments = new ArrayList<>();
        for (FuncFParam funcFParam : funcFParams.getFuncFParam()) {
            arguments.add(visitArgument(funcFParam));
        }
        return arguments;
    }

    public static IrArgument visitArgument(FuncFParam funcFParam) {
        IrType type = visitBType((BType) funcFParam.getComponent(0));
        String ident = ((TokenNode) funcFParam.getComponent(1)).getName();
        if (funcFParam.hasExps()) {
            ArrayList<Integer> dimensions = getDimensions(funcFParam.getExps());
            type = getIrType(type, dimensions);
        }
        if (funcFParam.isPointer()) {
            type = new IrPointerType(type);
        }
        Symbol argumentSymbol = new Symbol(ident, type, Symbol.AddressType.AR);
        SymbolManager.addSymbol(argumentSymbol);
        return (IrArgument) argumentSymbol.getAddress();
    }

    public static IrType visitBType(BType bType) {
        return switch (((TokenNode) bType.getComponent(0)).getName()) {
            case "int" ->
                    IrTypeFactory.getIntType();
            case "float" ->
                    IrTypeFactory.getFloatType();
            default ->
                    throw new IllegalStateException("Unexpected value: " + ((TokenNode) bType.getComponent(0)).getName());
        };
    }

    //  同DeclVisitor内容，复制粘贴
    public static ArrayList<Integer> getDimensions(ArrayList<Exp> exps) {
        ArrayList<Integer> dimensions = new ArrayList<>();
        for (Exp exp: exps) {
            dimensions.add(IrConstant.getIntValue(ExpComputer.computeExp(exp)));
        }
        return dimensions;
    }

    public static IrType getIrType(IrType basicType, ArrayList<Integer> dimensions) {
        return DeclVisitor.getIrType(basicType, dimensions);
    }
}
