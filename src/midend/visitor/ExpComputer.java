package midend.visitor;

import frontend.ast.Node;
import frontend.ast.exp.*;
import frontend.ast.token.TokenNode;
import frontend.ast.token.ValueConst;
import frontend.lexer.TokenType;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.type.IrType;
import midend.symbol.Symbol;
import midend.symbol.SymbolManager;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Queue;

public class ExpComputer {
    public static IrConstant computeConstExp(ConstExp constExp) {
        return computeAddExp((AddExp) constExp.getComponent(0));
    }

    public static IrConstant computeExp(Exp exp) {
        return computeAddExp((AddExp) exp.getComponent(0));
    }

    public static IrConstant computeAddExp(AddExp addExp) {
        IrConstant ans = computeMulExp((MulExp) addExp.getComponent(0));
        for (int i = 1; i < addExp.size(); i += 2) {
            TokenType type = ((TokenNode) addExp.getComponent(i)).getType();
            IrConstant rhs = computeMulExp((MulExp) addExp.getComponent(i + 1));
            ans = IrConstant.computeBinary(type, ans, rhs);
        }
        return ans;
    }

    public static IrConstant computeMulExp(MulExp mulExp) {
        IrConstant ans = computeUnaryExp((UnaryExp) mulExp.getComponent(0));
        for (int i = 1; i < mulExp.size(); i += 2) {
            TokenType type = ((TokenNode) mulExp.getComponent(i)).getType();
            IrConstant rhs = computeUnaryExp((UnaryExp) mulExp.getComponent(i + 1));
            ans = IrConstant.computeBinary(type, ans, rhs);
        }
        return ans;
    }

    public static IrConstant computeUnaryExp(UnaryExp unaryExp) {
        IrConstant ans = computeUnaryExp2((UnaryExp2) unaryExp.getComponent(unaryExp.size() - 1));
        for (int i = unaryExp.size() - 2; i >= 0; i--) {
            TokenType type = ((TokenNode) unaryExp.getComponent(i).getComponent(0)).getType();
            ans = IrConstant.computeUnary(type, ans);
        }
        return ans;
    }

    public static IrConstant computeUnaryExp2(UnaryExp2 unaryExp2) {
        if (unaryExp2.getComponent(0) instanceof PrimaryExp primaryExp) {
            return computePrimaryExp(primaryExp);
        }
        return null;
    }

    public static IrConstant computePrimaryExp(PrimaryExp primaryExp) {
        Node node = primaryExp.getComponent(0);
        if (node instanceof LVal lVal) {
            return computeLVal(lVal);
        }
        else if (node instanceof ValueConst valueConst) {
            return computeValueConst(valueConst);
        }
        else {
            return computeExp((Exp) primaryExp.getComponent(1));
        }
    }

    public static IrConstant computeLVal(LVal lVal) {
        String name = lVal.getIdent();
        Symbol symbol = SymbolManager.getSymbol(name);
        IrConstant value = symbol.getValue();
        IrType type = value.getType();
        if (type.isArray()) {
            ArrayList<Exp> exps = lVal.getExps();
            Queue<Integer> index = new ArrayDeque<>();
            for (Exp exp: exps) {
                index.offer(IrConstant.getIntValue(ExpComputer.computeExp(exp)));
            }
            return ((IrArrayValue) value).getBasicValue(index);
        }
        else {
            return value;
        }
    }

    public static IrConstant computeValueConst(ValueConst valueConst) {
        if (valueConst.getType() == TokenType.INTCONST) {
            return new IrIntValue(Integer.decode(valueConst.getName()));
        }
        else if (valueConst.getType() == TokenType.FLOATCONST) {
            return new IrFloatValue(Float.parseFloat(valueConst.getName()));
        }
        return null;
    }
}
