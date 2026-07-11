package midend.visitor;

import frontend.ast.Node;
import frontend.ast.decl.value.*;
import frontend.ast.exp.ConstExp;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.llvm.type.derived.IrArrayType;
import midend.symbol.Symbol;
import midend.symbol.SymbolManager;

import java.util.ArrayList;

public class DeclVisitor {
    public static void visitDecl(Decl decl) {
        Node node = decl.getComponent(0);
        if (node instanceof ConstDecl) {
            visitConstDecl((ConstDecl) node);
        }
        else if (SymbolManager.isGlobal()) {
            visitGlobalVarDecl((VarDecl) node);
        }
        else {
            visitLocalVarDecl((VarDecl) node);
        }
    }

    public static void visitConstDecl(ConstDecl constDecl) {
        IrType basic = getBasicType((BType) constDecl.getComponent(1));
        ArrayList<ConstDef> constDefs = constDecl.getConstDefs();
        for (ConstDef constDef: constDefs) {
            String name = constDef.getIdent();
            ArrayList<Integer> dimension = getDimensions(constDef.getConstExps());
            IrType type = getIrType(basic, dimension);
            IrConstant value = getInitValue(constDef.getConstInitVal(), type);
            if (value instanceof IrArrayValue irArrayValue) {
                irArrayValue.fillWithZero();
            }
            Symbol symbol = new Symbol(name, value);
            SymbolManager.addSymbol(symbol);
            symbol.setIrValue(IrBuilder.generateGlobalValue(type, value));
        }
    }

    public static void visitGlobalVarDecl(VarDecl varDecl) {
        IrType basic = getBasicType((BType) varDecl.getComponent(0));
        ArrayList<VarDef> varDefs = varDecl.getVarDefs();
        for (VarDef varDef: varDefs) {
            String name = varDef.getIdent();
            ArrayList<Integer> dimension = getDimensions(varDef.getConstExps());
            IrType type = getIrType(basic, dimension);

            IrConstant value;
            if (varDef.hasInitVal()) {
                value = getInitValue(varDef.getInitVal(), type);
                if (value instanceof IrArrayValue irArrayValue) {
                    irArrayValue.fillWithZero();
                }
            }
            else {
                value = type.zero();
            }

            Symbol symbol = new Symbol(name, value);
            SymbolManager.addSymbol(symbol);
            symbol.setIrValue(IrBuilder.generateGlobalValue(type, value));
        }
    }

    public static void visitLocalVarDecl(VarDecl varDecl) {
        IrType basic = getBasicType((BType) varDecl.getComponent(0));
        ArrayList<VarDef> varDefs = varDecl.getVarDefs();
        for (VarDef varDef: varDefs) {
            String name = varDef.getIdent();
            ArrayList<Integer> dimension = getDimensions(varDef.getConstExps());
            IrType type = getIrType(basic, dimension);
            IrValue addr = IrBuilder.generateAllocaInst(type);
            Symbol symbol = new Symbol(name);
            SymbolManager.addSymbol(symbol);
            symbol.setIrValue(addr);

            if (varDef.hasInitVal()) {
                IrValue value = getVarInit(varDef.getInitVal(), type);
                storeValue(addr, value);
            }
        }
    }

    public static IrType getBasicType(BType bType) {
        return bType.getType().equals("int") ? IrTypeFactory.getIntType() : IrTypeFactory.getFloatType();
    }

    public static ArrayList<Integer> getDimensions(ArrayList<ConstExp> constExps) {
        ArrayList<Integer> dimensions = new ArrayList<>();
        for (ConstExp constExp: constExps) {
            dimensions.add(IrConstant.getIntValue(ExpComputer.computeConstExp(constExp)));
        }
        return dimensions;
    }

    public static IrType getIrType(IrType basicType, ArrayList<Integer> dimensions) {
        IrType irType = basicType;
        for (int i = dimensions.size() - 1; i >= 0; i--) {
            irType = IrTypeFactory.getArrayType(irType, dimensions.get(i));
        }
        return irType;
    }

    public static IrConstant getInitValue(ConstInitVal constInitVal, IrType type) {
        if (type.isArray()) {
            ArrayList<ConstInitVal> constInitVals = constInitVal.getConstInitVals();
            IrArrayValue values = new IrArrayValue((IrArrayType) type);
            for (ConstInitVal constInitVal1: constInitVals) {
                if (constInitVal1.isConstExp()) {
                    values.addBasicValue(ExpComputer.computeConstExp(constInitVal1.getConstExp()));
                }
                else {
                    values.addElementValue(getInitValue(constInitVal1, ((IrArrayType) type).getElementType()));
                }
            }
            return values;
        }
        else {
            if (type.isInt()) {
                return IrConstant.toIntValue(ExpComputer.computeConstExp(constInitVal.getConstExp()));
            }
            else if (type.isFloat()) {
                return IrConstant.toFloatValue(ExpComputer.computeConstExp(constInitVal.getConstExp()));
            }
            throw new RuntimeException("type is undefined");
        }
    }

    public static IrConstant getInitValue(InitVal initVal, IrType type) {
        if (type.isArray()) {
            ArrayList<InitVal> initVals = initVal.getInitVals();
            IrArrayValue values = new IrArrayValue((IrArrayType) type);
            for (InitVal initVal1: initVals) {
                if (initVal1.isExp()) {
                    values.addBasicValue(ExpComputer.computeExp(initVal1.getExp()));
                }
                else {
                    values.addElementValue(getInitValue(initVal1, ((IrArrayType) type).getElementType()));
                }
            }
            return values;
        }
        else {
            if (type.isInt()) {
                return IrConstant.toIntValue(ExpComputer.computeExp(initVal.getExp()));
            }
            else if (type.isFloat()) {
                return IrConstant.toFloatValue(ExpComputer.computeExp(initVal.getExp()));
            }
            throw new RuntimeException("type is undefined");
        }
    }

    public static IrValue getVarInit(InitVal initVal, IrType type) {
        if (type.isArray()) {
            ArrayList<InitVal> initVals = initVal.getInitVals();
            VarInitializer varInitializer = new VarInitializer((IrArrayType) type);
            for (InitVal initVal1: initVals) {
                if (initVal1.isExp()) {
                    varInitializer.addBasicValue(ExpVisitor.visitExp(initVal1.getExp()));
                }
                else {
                    varInitializer.addElementValue(getVarInit(initVal1, ((IrArrayType) type).getElementType()));
                }
            }
            return varInitializer;
        }
        else {
            return ExpVisitor.toTargetType(ExpVisitor.visitExp(initVal.getExp()), type);
        }
    }

    public static void storeValue(IrValue addr, IrValue value) {
        if (!value.getType().isArray()) {
            IrBuilder.generateStoreInstr(addr, value);
        }
        else {
            VarInitializer varInitializer = (VarInitializer) value;
            varInitializer.fillWithZero();
            varInitializer.storeValue(addr, new ArrayList<>());
        }
    }
}
