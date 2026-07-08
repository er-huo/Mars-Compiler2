package midend.visitor;

import frontend.ast.exp.AddExp;
import frontend.ast.exp.Exp;
import frontend.ast.exp.MulExp;
import frontend.ast.exp.UnaryExp;
import frontend.ast.token.TokenNode;
import midend.llvm.IrValue;
import midend.llvm.instr.cal.BinaryOperator;

public class ExpVisitor {
    public static IrValue visitExp(Exp exp) {
        AddExp addExp = (AddExp) exp.getComponent(0);
        return visitAddExp(addExp);
    }

    public static IrValue visitAddExp(AddExp addExp) {
        if (!addExp.isRecursive()) {
            return visitMulExp((MulExp) addExp.getComponent(0));
        } else {
            IrValue addValue = visitAddExp((AddExp) addExp.getComponent(0));
            IrValue mulValue = visitMulExp((MulExp) addExp.getComponent(2));
            return new BinaryOperator(addValue, mulValue, visitOp(((TokenNode) addExp.getComponent(1)).getName()));
        }
    }

    public static IrValue visitMulExp(MulExp mulExp) {
        if (!mulExp.isRecursive()) {
            return visitUnaryExp((UnaryExp) mulExp.getComponent(0));
        } else {
            IrValue mulValue = visitMulExp((MulExp) mulExp.getComponent(0));
            IrValue unaryValue = visitUnaryExp((UnaryExp) mulExp.getComponent(2));
            return new BinaryOperator(mulValue, unaryValue, visitOp(((TokenNode) mulExp.getComponent(1)).getName()));
        }
    }

    public static IrValue visitUnaryExp(UnaryExp unaryExp) {

    }

    public static BinaryOperator.OP visitOp(String s) {
        if (s.equals("+")) {
            return BinaryOperator.OP.ADD;
        }
        if (s.equals("-")) {
            return BinaryOperator.OP.SUB;
        }
        if (s.equals("*")) {
            return BinaryOperator.OP.MUL;
        }
        if (s.equals("/")) {
            return BinaryOperator.OP.DIV;
        }
        if (s.equals("%")) {
            return BinaryOperator.OP.REM;
        }
        throw new IllegalArgumentException("Unknown operator: " + s);
    }
}
