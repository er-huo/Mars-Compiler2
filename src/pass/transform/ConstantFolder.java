package pass.transform;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrBoolValue;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.FptosiInst;
import midend.llvm.instr.cal.SitofpInst;
import midend.llvm.instr.cal.ZextInst;

final class ConstantFolder {

    private ConstantFolder() {
    }

    static IrConstant fold(IrInstruction instruction) {
        if (instruction instanceof BinaryOperator binary) {
            return foldBinary(binary.getOpType(), binary.getLhs(), binary.getRhs());
        }
        if (instruction instanceof CmpInst cmp) {
            return foldCmp(cmp.getCmpType(), cmp.getOpType(), cmp.getLhs(), cmp.getRhs());
        }
        if (instruction instanceof ZextInst zext) {
            Integer value = intOf(zext.getValue());
            return value == null ? null : new IrIntValue(value);
        }
        if (instruction instanceof SitofpInst sitofp) {
            Integer value = intOf(sitofp.getValue());
            return value == null ? null : new IrFloatValue(value);
        }
        if (instruction instanceof FptosiInst fptosi) {
            Float value = floatOf(fptosi.getValue());
            if (value == null || Float.isNaN(value)
                    || value >= 2147483648.0f || value <= -2147483649.0f) {
                return null;        // C 的越界转换是 UB，不冒险
            }
            return new IrIntValue((int) (float) value);
        }
        return null;
    }

    private static IrConstant foldBinary(BinaryOperator.OpType op, IrValue lhs, IrValue rhs) {
        Integer a = intOf(lhs);
        Integer b = intOf(rhs);
        if (a != null && b != null) {
            return switch (op) {
                case ADD -> new IrIntValue(a + b);
                case SUB -> new IrIntValue(a - b);
                case MUL -> new IrIntValue(a * b);
                case SDIV -> b == 0 ? null : new IrIntValue(a / b);
                case SREM -> b == 0 ? null : new IrIntValue(a % b);
                default -> null;
            };
        }
        Float x = floatOf(lhs);
        Float y = floatOf(rhs);
        if (x == null || y == null) {
            return null;
        }

        Float result = switch (op) {
            case FADD -> x + y;
            case FSUB -> x - y;
            case FMUL -> x * y;
            case FDIV -> x / y;
            default -> null;
        };
        if (result == null || Float.isNaN(result) || Float.isInfinite(result)) {
            return null;
        }
        return new IrFloatValue(result);
    }

    private static IrConstant foldCmp(CmpInst.CmpType cmpType, CmpInst.OpType op,
                                      IrValue lhs, IrValue rhs) {
        if (cmpType == CmpInst.CmpType.ICMP) {
            Integer a = intOf(lhs);
            Integer b = intOf(rhs);
            if (a == null || b == null) {
                return null;
            }
            Boolean result = switch (op) {
                case EQ -> a.intValue() == b.intValue();
                case NE -> a.intValue() != b.intValue();
                case SLT -> a < b;
                case SLE -> a <= b;
                case SGT -> a > b;
                case SGE -> a >= b;
                default -> null;
            };
            return result == null ? null : new IrBoolValue(result ? 1 : 0);
        }
        Float x = floatOf(lhs);
        Float y = floatOf(rhs);
        if (x == null || y == null || Float.isNaN(x) || Float.isNaN(y)) {
            return null;        // 含 NaN 的有序比较不折叠
        }
        Boolean result = switch (op) {
            case OEQ -> x.floatValue() == y.floatValue();
            case ONE -> x.floatValue() != y.floatValue();
            case OLT -> x < y;
            case OLE -> x <= y;
            case OGT -> x > y;
            case OGE -> x >= y;
            default -> null;
        };
        return result == null ? null : new IrBoolValue(result ? 1 : 0);
    }

    static IrValue simplify(IrInstruction instruction) {
        if (instruction instanceof BinaryOperator binary) {
            return simplifyBinary(binary);
        }
        if (instruction instanceof CmpInst cmp) {
            return simplifyCmp(cmp);
        }
        return null;
    }

    private static IrValue simplifyBinary(BinaryOperator binary) {
        IrValue lhs = binary.getLhs();
        IrValue rhs = binary.getRhs();
        Integer a = intOf(lhs);
        Integer b = intOf(rhs);
        return switch (binary.getOpType()) {
            case ADD -> {
                if (isInt(b, 0)) yield lhs;
                yield isInt(a, 0) ? rhs : null;
            }
            case SUB -> {
                if (isInt(b, 0)) yield lhs;
                yield lhs == rhs ? new IrIntValue(0) : null;      // x - x == 0
            }
            case MUL -> {
                if (isInt(b, 1)) yield lhs;
                if (isInt(a, 1)) yield rhs;
                if (isInt(b, 0) || isInt(a, 0)) yield new IrIntValue(0);
                yield null;
            }
            case SDIV -> isInt(b, 1) ? lhs : null;
            case SREM -> isInt(b, 1) ? new IrIntValue(0) : null;
            default -> null;                                       // 浮点一律不动
        };
    }

    private static IrValue simplifyCmp(CmpInst cmp) {
        if (cmp.getCmpType() != CmpInst.CmpType.ICMP || cmp.getLhs() != cmp.getRhs()) {
            return null;
        }
        return switch (cmp.getOpType()) {
            case EQ, SLE, SGE -> new IrBoolValue(1);
            case NE, SLT, SGT -> new IrBoolValue(0);
            default -> null;
        };
    }

    private static boolean isInt(Integer value, int expected) {
        return value != null && value == expected;
    }

    static Integer intOf(IrValue value) {
        if (value instanceof IrIntValue intValue) {
            return intValue.getValue();
        }
        if (value instanceof IrBoolValue boolValue) {
            return boolValue.getValue();
        }
        return null;
    }

    static Float floatOf(IrValue value) {
        return value instanceof IrFloatValue floatValue ? floatValue.getValue() : null;
    }

    static Object valueKey(IrConstant constant) {
        if (constant instanceof IrIntValue value) {
            return "i:" + value.getValue();
        }
        if (constant instanceof IrBoolValue value) {
            return "b:" + value.getValue();
        }
        if (constant instanceof IrFloatValue value) {
            return "f:" + Float.floatToRawIntBits(value.getValue());
        }
        return constant;
    }
}