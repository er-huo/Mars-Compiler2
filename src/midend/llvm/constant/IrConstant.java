package midend.llvm.constant;

import frontend.lexer.TokenType;
import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.type.IrType;

public class IrConstant extends IrValue {

    public IrConstant(IrType type, String name) {
        super(type, name);
    }

    public static IrConstant computeBinary(TokenType type, IrConstant lhs, IrConstant rhs) {
        if (lhs instanceof IrFloatValue || rhs instanceof IrFloatValue) {
            float lv = getFloatValue(lhs);
            float rv = getFloatValue(rhs);
            return switch (type) {
                case PLUS -> new IrFloatValue(lv + rv);
                case MINUS -> new IrFloatValue(lv - rv);
                case MUL -> new IrFloatValue(lv * rv);
                case DIV -> new IrFloatValue(lv / rv);
                default -> null;
            };
        }
        else {
            int lv = getIntValue(lhs);
            int rv = getIntValue(rhs);
            return switch (type) {
                case PLUS -> new IrIntValue(lv + rv);
                case MINUS -> new IrIntValue(lv - rv);
                case MUL -> new IrIntValue(lv * rv);
                case DIV -> new IrIntValue(lv / rv);
                case MOD -> new IrIntValue(lv % rv);
                default -> null;
            };
        }
    }

    public static IrConstant computeUnary(TokenType type, IrConstant value) {
        if (value instanceof IrFloatValue irFloatValue) {
            float number = irFloatValue.getValue();
            return switch (type) {
                case PLUS -> irFloatValue;
                case MINUS -> new IrFloatValue(-number);
                case NOT -> new IrIntValue(number == 0 ? 1 : 0);
                default -> null;
            };
        }
        else {
            int number = ((IrIntValue) value).getValue();
            return switch (type) {
                case PLUS -> value;
                case MINUS -> new IrIntValue(-number);
                case NOT -> new IrIntValue(number == 0 ? 1 : 0);
                default -> null;
            };
        }
    }

    public static IrIntValue toIntValue(IrConstant value) {
        if (value instanceof IrFloatValue) {
            return new IrIntValue(getIntValue(value));
        }
        return (IrIntValue) value;
    }

    public static IrFloatValue toFloatValue(IrConstant value) {
        if (value instanceof IrIntValue) {
            return new IrFloatValue(getFloatValue(value));
        }
        return (IrFloatValue) value;
    }

    public static float getFloatValue(IrConstant value) {
        if (value instanceof IrIntValue irIntValue) {
            return irIntValue.getValue();
        }
        return ((IrFloatValue) value).getValue();
    }

    public static int getIntValue(IrConstant value) {
        if (value instanceof IrIntValue irIntValue) {
            return irIntValue.getValue();
        }
        return (int) ((IrFloatValue) value).getValue();
    }
}
