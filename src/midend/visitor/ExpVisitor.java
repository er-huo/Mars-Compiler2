package midend.visitor;

import frontend.ast.exp.*;
import frontend.ast.token.TokenNode;
import frontend.ast.token.ValueConst;
import frontend.lexer.TokenType;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrBlock;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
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
            value = switch (((TokenNode) unaryExp.getComponent(i)).getType()) {
                case NOT -> IrBuilder.generateCmpInst(TokenType.EQ, value, value.getType().zero());
                case MINUS -> IrBuilder.generateBinaryOperator(TokenType.MINUS, value.getType().zero(), value);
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
        String name = lVal.getIdent();
        Symbol symbol = SymbolManager.getSymbol(name);
        IrValue value = symbol.getIrValue();

        if (isAddr) {
            return value;
        }
        else {
            return IrBuilder.generateLoadInstr(value);
        }
    }

    public static IrValue visitFunc(UnaryExp2 unaryExp2) {
        return null;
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
