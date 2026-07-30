package midend.visitor;

import frontend.ast.Node;
import frontend.ast.decl.value.*;
import frontend.ast.exp.ConstExp;
import frontend.lexer.TokenType;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.frame.IrBlock;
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

    /**
     * 小到这个规模的局部数组，初始化直接摊成直线 store，不生成置零循环。
     *
     * <p>循环的每轮除了那条 store，还要一条 load / 一条比较 / 一条自增 / 一条跳转，
     * 而且给中端凭空多出一个循环去分析（LICM、强度削减都会在上面白做功）。
     * 直线展开则是每个元素恰好一条 store。上限取 32：再大就该用循环，
     * 否则函数体膨胀得不偿失。
     */
    private static final int MAX_UNROLLED_ELEMENTS = 32;

    public static void storeValue(IrValue addr, IrValue value) {
        if (!value.getType().isArray()) {
            IrBuilder.generateStoreInstr(addr, value);
            return;
        }
        VarInitializer varInitializer = (VarInitializer) value;
        IrArrayType arrayType = (IrArrayType) varInitializer.getType();
        IrType scalarType = scalarTypeOf(arrayType);
        ArrayList<IrValue> flat = varInitializer.flatten(scalarType);
        if (flat.size() <= MAX_UNROLLED_ELEMENTS) {
            storeFlat(addr, arrayType, flat);
            return;
        }
        emitZeroLoop(addr, arrayType);
        varInitializer.storeValue(addr, new ArrayList<>());
    }

    /** 按展平顺序逐个元素 store；下标由展平序号还原成各维下标。 */
    private static void storeFlat(IrValue addr, IrArrayType arrayType, ArrayList<IrValue> flat) {
        int dims = countDims(arrayType);
        int[] lengths = new int[dims];
        IrType current = arrayType;
        for (int i = 0; i < dims; i++) {
            lengths[i] = ((IrArrayType) current).getLen();
            current = ((IrArrayType) current).getElementType();
        }
        for (int offset = 0; offset < flat.size(); offset++) {
            ArrayList<IrValue> index = new ArrayList<>(dims);
            int rest = offset;
            for (int i = dims - 1; i >= 0; i--) {
                index.add(0, IrIntValue.of(rest % lengths[i]));
                rest /= lengths[i];
            }
            IrBuilder.generateStoreInstr(IrBuilder.generateGepInst(addr, index), flat.get(offset));
        }
    }

    private static IrType scalarTypeOf(IrType type) {
        IrType current = type;
        while (current.isArray()) {
            current = ((IrArrayType) current).getElementType();
        }
        return current;
    }

    private static void emitZeroLoop(IrValue addr, IrArrayType arrayType) {
        IrType basic = arrayType;
        int total = 1;
        while (basic.isArray()) {
            IrArrayType arr = (IrArrayType) basic;
            total *= arr.getLen();
            basic = arr.getElementType();
        }

        ArrayList<IrValue> zeroIndex = new ArrayList<>();
        int dims = countDims(arrayType);
        for (int i = 0; i < dims; i++) {
            zeroIndex.add(IrIntValue.of(0));
        }
        IrValue base = IrBuilder.generateGepInst(addr, zeroIndex);

        IrValue counter = IrBuilder.generateAllocaInst(IrTypeFactory.getIntType());
        IrBuilder.generateStoreInstr(counter, IrIntValue.of(0));

        IrBlock condBlock = IrBuilder.generateBlock();
        IrBuilder.generateJumpInstr(condBlock);
        IrBuilder.setCurBlock(condBlock);

        IrValue cnt = IrBuilder.generateLoadInstr(counter);
        IrValue cmp = IrBuilder.generateCmpInst(TokenType.LT, cnt, IrIntValue.of(total));

        IrBlock bodyBlock = IrBuilder.generateBlock();
        IrBlock endBlock = IrBuilder.generateBlock();
        IrBuilder.generateBrInst(cmp, bodyBlock, endBlock);

        IrBuilder.setCurBlock(bodyBlock);
        ArrayList<IrValue> stepIndex = new ArrayList<>();
        stepIndex.add(cnt);
        IrValue elemAddr = IrBuilder.generatePtrGepInst(base, stepIndex);
        IrBuilder.generateStoreInstr(elemAddr, basic.zero());
        IrValue cnt2 = IrBuilder.generateLoadInstr(counter);
        IrValue next = IrBuilder.generateBinaryOperator(TokenType.PLUS, cnt2, IrIntValue.of(1));
        IrBuilder.generateStoreInstr(counter, next);
        IrBuilder.generateJumpInstr(condBlock);

        IrBuilder.setCurBlock(endBlock);
    }

    private static int countDims(IrType type) {
        int dims = 0;
        while (type.isArray()) {
            type = ((IrArrayType) type).getElementType();
            dims++;
        }
        return dims;
    }
}
