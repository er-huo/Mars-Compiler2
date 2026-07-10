package midend.visitor;

import frontend.ast.exp.AddExp;
import frontend.ast.exp.Exp;
import frontend.ast.exp.MulExp;
import frontend.ast.exp.UnaryExp;
import frontend.ast.token.TokenNode;
import frontend.lexer.TokenType;
import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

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

    }

    public static IrValue toTargetType(IrValue value, IrType type) {
        if (type.isFloat()) {
            if (value.getType().isFloat()) {
                return value;
            }
            else if (value.getType().isInt()) {
                return IrBuilder.generateFptosiInst(IrTypeFactory.getFloatType(), value);
            }
            else {
                return IrBuilder.generateCmpInst(TokenType.NE, value, value.getType().zero());
            }
        }
        else if (type.isInt()) {
            if (value.getType().isFloat()) {
                return IrBuilder.generateSitofpInst(IrTypeFactory.getFloatType(), value);
            }
            else if (value.getType().isInt()) {
                return value;
            }
            else {
                return IrBuilder.generateCmpInst(TokenType.NE, value, value.getType().zero());
            }
        }
        else {
            if (value.getType().isFloat()) {
                return IrBuilder.generateSitofpInst(IrTypeFactory.getFloatType(), value);
            }
            else if (value.getType().isInt()) {
                return IrBuilder.generateZextInst(IrTypeFactory.getIntType(), value);
            }
            else {
                return value;
            }
        }
    }
}
