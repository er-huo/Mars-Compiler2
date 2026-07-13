package midend.visitor;

import frontend.ast.decl.func.FuncRParams;
import frontend.ast.exp.*;
import frontend.ast.token.Ident;
import frontend.ast.token.TokenNode;
import frontend.ast.token.ValueConst;
import frontend.lexer.TokenType;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.LibFunction;
import midend.llvm.global.IrGlobalString;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.llvm.type.derived.IrPointerType;
import midend.symbol.Symbol;
import midend.symbol.SymbolManager;

import java.util.ArrayList;

public class ExpVisitor {

    public static IrValue visitExp(Exp exp) {
        return visitAddExp((AddExp) exp.getComponent(0));
    }

    public static IrValue visitAddExp(AddExp addExp) {
        IrValue value = visitMulExp((MulExp) addExp.getComponent(0));
        for (int i = 1; i < addExp.size(); i += 2) {
            TokenNode tokenNode = (TokenNode) addExp.getComponent(i);
            MulExp mulExp = (MulExp) addExp.getComponent(i + 1);
            IrValue value1 = visitMulExp(mulExp);
            IrType resultType = IrType.computeResultType(value.getType(), value1.getType());
            IrValue lhs = toTargetType(value, resultType);
            IrValue rhs = toTargetType(value1, resultType);
            value =  IrBuilder.generateBinaryOperator(tokenNode.getType(), lhs, rhs);
        }
        return value;
    }

    public static IrValue visitMulExp(MulExp mulExp) {
        IrValue value = visitUnaryExp((UnaryExp) mulExp.getComponent(0));
        for (int i = 1; i < mulExp.size(); i += 2) {
            TokenNode tokenNode = (TokenNode) mulExp.getComponent(i);
            UnaryExp unaryExp = (UnaryExp) mulExp.getComponent(i + 1);
            IrValue value1 = visitUnaryExp(unaryExp);
            IrType resultType = IrType.computeResultType(value.getType(), value1.getType());
            IrValue lhs = toTargetType(value, resultType);
            IrValue rhs = toTargetType(value1, resultType);
            value = IrBuilder.generateBinaryOperator(tokenNode.getType(), lhs, rhs);
        }
        return value;
    }

    public static IrValue visitUnaryExp(UnaryExp unaryExp) {
        IrValue value = visitUnaryExp2((UnaryExp2) unaryExp.getComponent(unaryExp.size() - 1));
        for (int i = unaryExp.size() - 2; i >= 0; i--) {
            value = switch (((TokenNode) unaryExp.getComponent(i).getComponent(0)).getType()) {
                case NOT -> IrBuilder.generateCmpInst(TokenType.EQ, value, value.getType().zero());
                case MINUS -> {
                    if (value.getType().isBool()) {
                        value = IrBuilder.generateZextInst(IrTypeFactory.getIntType(), value);
                    }
                    yield IrBuilder.generateBinaryOperator(TokenType.MINUS, value.getType().zero(), value);
                }
                default -> value;
            };
        }
        return value;
    }

    public static IrValue visitUnaryExp2(UnaryExp2 unaryExp2) {
        if (unaryExp2.getComponent(0) instanceof PrimaryExp) {
            return visitPrimaryExp((PrimaryExp) unaryExp2.getComponent(0));
        }
        else {
            return visitFunc(unaryExp2);
        }
    }

    public static IrValue visitPrimaryExp(PrimaryExp primaryExp) {
        if (primaryExp.getComponent(0) instanceof LVal lVal) {
            return visitLVal(lVal, false);
        }
        else if (primaryExp.getComponent(0) instanceof ValueConst valueConst) {
            return ExpComputer.computeValueConst(valueConst);
        }
        else {
            return visitExp((Exp) primaryExp.getComponent(1));
        }
    }

    public static IrValue visitLVal(LVal lVal, boolean isAddr) {
        IrValue addr = getLValAddr(lVal);
        if (isAddr) {
            return addr;
        }
        else {
            return IrBuilder.generateLoadInstr(addr);
        }
    }

    private static IrValue getLValAddr(LVal lVal) {
        String name = lVal.getIdent();
        Symbol symbol = SymbolManager.getSymbol(name);
        IrValue addr = symbol.getIrValue();
        ArrayList<Exp> exps = lVal.getExps();

        boolean isParam = ((IrPointerType) addr.getType()).getReferenceType().isPointer();

        if (isParam) {
            IrValue rawPtr = IrBuilder.generateLoadInstr(addr);
            if (exps.isEmpty()) {
                addr = rawPtr;
            }
            else {
                ArrayList<IrValue> indices = getIndices(exps);
                addr = IrBuilder.generatePtrGepInst(rawPtr, indices);
            }
        }
        else if (!exps.isEmpty()) {
            ArrayList<IrValue> indices = getIndices(exps);
            addr = IrBuilder.generateGepInst(addr, indices); // 有前导0
        }
        return addr;
    }

    private static ArrayList<IrValue> getIndices(ArrayList<Exp> exps) {
        ArrayList<IrValue> indices = new ArrayList<>();
        for (Exp exp : exps) {
            indices.add(toTargetType(visitExp(exp), IrTypeFactory.getIntType()));
        }
        return indices;
    }

    public static IrValue visitFunc(UnaryExp2 unaryExp2) {
        Ident ident = (Ident) unaryExp2.getComponent(0);
        String name = ident.getName();
        Symbol symbol = SymbolManager.getSymbol(name);
        IrFunction function = (IrFunction) symbol.getIrValue();

        if (name.equals(LibFunction.STARTTIME) || name.equals(LibFunction.STOPTIME)) {
            ArrayList<IrValue> args = new ArrayList<>();
            args.add(new IrIntValue(ident.getLineId()));
            return IrBuilder.generateCallInst(function, args);
        }
        if (name.equals(LibFunction.PUTF)) {
            return visitPutf(function, unaryExp2);
        }

        ArrayList<IrArgument> params = function.getArguments();

        ArrayList<IrValue> args = new ArrayList<>();
        if (unaryExp2.getComponent(2) instanceof FuncRParams funcRParams) {
            ArrayList<Exp> exps = funcRParams.getExps();
            for (int i = 0; i < exps.size(); i++) {
                args.add(visitCallArg(exps.get(i), params.get(i).getType()));
            }
        }

        return IrBuilder.generateCallInst(function, args);
    }

    private static IrValue visitPutf(IrFunction function, UnaryExp2 unaryExp2) {
        ArrayList<Exp> exps = ((FuncRParams) unaryExp2.getComponent(2)).getExps();

        ValueConst strConst = extractStringConst(exps.get(0));
        IrGlobalString globalString = IrBuilder.generateGlobalString(strConst.getName());
        IrValue formatPtr = IrBuilder.generateStringGepInst(globalString);

        ArrayList<IrValue> args = new ArrayList<>();
        args.add(formatPtr);
        for (int i = 1; i < exps.size(); i++) {
            args.add(visitExp(exps.get(i)));
        }
        return IrBuilder.generateCallInst(function, args);
    }

    private static ValueConst extractStringConst(Exp exp) {
        AddExp addExp = (AddExp) exp.getComponent(0);
        MulExp mulExp = (MulExp) addExp.getComponent(0);
        UnaryExp unaryExp = (UnaryExp) mulExp.getComponent(0);
        UnaryExp2 unaryExp2 = (UnaryExp2) unaryExp.getComponent(unaryExp.size() - 1);
        PrimaryExp primaryExp = (PrimaryExp) unaryExp2.getComponent(0);
        return (ValueConst) primaryExp.getComponent(0);
    }

    private static IrValue visitCallArg(Exp exp, IrType paramType) {
        if (paramType.isPointer()) {
            LVal lVal = extractLVal(exp);
            return visitArrayArg(lVal, (IrPointerType) paramType);
        }
        else {
            return toTargetType(visitExp(exp), paramType);
        }
    }

    private static LVal extractLVal(Exp exp) {
        AddExp addExp = (AddExp) exp.getComponent(0);
        MulExp mulExp = (MulExp) addExp.getComponent(0);
        UnaryExp unaryExp = (UnaryExp) mulExp.getComponent(0);
        UnaryExp2 unaryExp2 = (UnaryExp2) unaryExp.getComponent(unaryExp.size() - 1);
        PrimaryExp primaryExp = (PrimaryExp) unaryExp2.getComponent(0);
        return (LVal) primaryExp.getComponent(0);
    }

    private static IrValue visitArrayArg(LVal lVal, IrPointerType paramType) {
        IrValue addr = getLValAddr(lVal);
        IrType curRef = ((IrPointerType) addr.getType()).getReferenceType();
        if (curRef.isArray() && curRef != paramType.getReferenceType()) {
            ArrayList<IrValue> zero = new ArrayList<>();
            zero.add(new IrIntValue(0));
            addr = IrBuilder.generateGepInst(addr, zero);
        }
        return addr;
    }

    public static void visitCond(Cond cond, IrBlock trueBlock, IrBlock falseBlock) {
        visitLOrExp((LOrExp) cond.getComponent(0), trueBlock, falseBlock);
    }

    public static void visitLOrExp(LOrExp lOrExp, IrBlock trueBlock, IrBlock falseBlock) {
        ArrayList<LAndExp> lAndExps = lOrExp.getLAndExps();
        for (int i = 0; i + 1 < lAndExps.size(); i++) {
            IrBlock nextBlock = IrBuilder.generateBlock();
            visitLAndExp(lAndExps.get(i), trueBlock, nextBlock);
            IrBuilder.setCurBlock(nextBlock);
        }
        visitLAndExp(lAndExps.getLast(), trueBlock, falseBlock);
    }

    public static void visitLAndExp(LAndExp lAndExp, IrBlock trueBlock, IrBlock falseBlock) {
        ArrayList<EqExp> eqExps = lAndExp.getEqExps();
        for (int i = 0; i + 1 < eqExps.size(); i++) {
            IrBlock nextBlock = IrBuilder.generateBlock();
            IrValue value = toTargetType(visitEqExp(eqExps.get(i)), IrTypeFactory.getBoolType());
            IrBuilder.generateBrInst(value, nextBlock, falseBlock);
            IrBuilder.setCurBlock(nextBlock);
        }
        IrValue value = toTargetType(visitEqExp(eqExps.getLast()), IrTypeFactory.getBoolType());
        IrBuilder.generateBrInst(value, trueBlock, falseBlock);
    }

    public static IrValue visitEqExp(EqExp eqExp) {
       IrValue value = visitRelExp((RelExp) eqExp.getComponent(0));
       for (int i = 1; i < eqExp.size(); i += 2) {
           TokenNode tokenNode = (TokenNode) eqExp.getComponent(i);
           RelExp relExp = (RelExp) eqExp.getComponent(i + 1);
           IrValue value1 = visitRelExp(relExp);
           IrType resultType = IrType.computeResultType(value.getType(), value1.getType());
           IrValue lhs = toTargetType(value, resultType);
           IrValue rhs = toTargetType(value1, resultType);
           value = IrBuilder.generateCmpInst(tokenNode.getType(), lhs, rhs);
       }
       return value;
    }

    public static IrValue visitRelExp(RelExp relExp) {
        IrValue value = visitAddExp((AddExp) relExp.getComponent(0));
        for (int i = 1; i < relExp.size(); i += 2) {
            TokenNode tokenNode = (TokenNode) relExp.getComponent(i);
            AddExp addExp = (AddExp) relExp.getComponent(i + 1);
            IrValue value1 = visitAddExp(addExp);
            IrType resultType = IrType.computeResultType(value.getType(), value1.getType());
            IrValue lhs = toTargetType(value, resultType);
            IrValue rhs = toTargetType(value1, resultType);
            value = IrBuilder.generateCmpInst(tokenNode.getType(), lhs, rhs);
        }
        return value;
    }

    public static IrValue toTargetType(IrValue value, IrType type) {
        if (value.getType().isFloat()) {
            if (type.isFloat()) {
                return value;
            }
            else if (type.isInt()) {
                return IrBuilder.generateFptosiInst(IrTypeFactory.getIntType(), value);
            }
            else {
                return IrBuilder.generateCmpInst(TokenType.NE, value, value.getType().zero());
            }
        }
        else if (value.getType().isInt()) {
            if (type.isFloat()) {
                return IrBuilder.generateSitofpInst(IrTypeFactory.getFloatType(), value);
            }
            else if (type.isInt()) {
                return value;
            }
            else {
                return IrBuilder.generateCmpInst(TokenType.NE, value, value.getType().zero());
            }
        }
        else {
            if (type.isFloat()) {
                return IrBuilder.generateSitofpInst(IrTypeFactory.getFloatType(), value);
            }
            else if (type.isInt()) {
                return IrBuilder.generateZextInst(IrTypeFactory.getIntType(), value);
            }
            else {
                return value;
            }
        }
    }
}
