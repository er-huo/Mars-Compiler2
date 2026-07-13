package midend.visitor;

import frontend.ast.decl.func.FuncDef;
import frontend.ast.decl.func.FuncFParam;
import frontend.ast.decl.func.FuncType;
import frontend.ast.decl.value.BType;
import frontend.ast.exp.Exp;
import frontend.ast.token.TokenNode;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrFunction;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.symbol.Symbol;
import midend.symbol.SymbolManager;

import java.util.ArrayList;

public class FuncVisitor {
    public static void visitFunc(FuncDef funcDef) {
        IrType type = getFuncType((FuncType) funcDef.getComponent(0));
        String name = funcDef.getIdent();
        Symbol symbol = new Symbol(name);
        SymbolManager.addSymbol(symbol);

        SymbolManager.stepIntoChildTable();

        IrFunction function = IrBuilder.generateFunc(type, name);
        ArrayList<IrArgument> irArguments = getArguments(funcDef.getFuncParams());
        function.setArguments(irArguments);

        symbol.setIrValue(function);

        BlockVisitor.visitBlock(funcDef.getBlock());
        IrBuilder.fixLastStmtIsReturn();

        SymbolManager.backToFather();
    }

    public static IrType getFuncType(FuncType funcType) {
        return switch (funcType.getType()) {
            case "int" -> IrTypeFactory.getIntType();
            case "float" -> IrTypeFactory.getFloatType();
            case "void" -> IrTypeFactory.getVoidType();
            default -> throw new RuntimeException("FuncType is undefined!!");
        };
    }

    public static ArrayList<IrArgument> getArguments(ArrayList<FuncFParam> funcFParams) {
        ArrayList<IrArgument> arguments = new ArrayList<>();
        for (FuncFParam funcFParam : funcFParams) {
            IrType type = getBasicType((BType) funcFParam.getComponent(0));
            String ident = ((TokenNode) funcFParam.getComponent(1)).getName();
            ArrayList<Integer> dimensions = getDimensions(funcFParam.getExps());
            type = getIrType(type, dimensions);
            if (funcFParam.isPointer()) {
                type = IrTypeFactory.getPointerType(type);
            }

            Symbol symbol = new Symbol(ident);
            SymbolManager.addSymbol(symbol);
            IrArgument argument = IrBuilder.generateArgument(type);

            IrValue addr = IrBuilder.generateAllocaInst(type);
            IrBuilder.generateStoreInstr(addr, argument);

            symbol.setIrValue(addr);
            arguments.add(argument);
        }
        return arguments;
    }

    public static IrType getBasicType(BType bType) {
        return bType.getType().equals("int") ? IrTypeFactory.getIntType() : IrTypeFactory.getFloatType();
    }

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
