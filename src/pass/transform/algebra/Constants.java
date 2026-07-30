package pass.transform.algebra;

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

/**
 * 全常量求值——把操作数全是常量的一条指令算成一个常量。
 *
 * <p><b>纯函数，不碰 IR。</b>SCCP 的格求值、{@link Identities}、{@link Polynomial}
 * 都建立在它上面；GVN 只用其中的 {@link #valueKey}。
 *
 * <p>整数溢出按 Java 的 int 回绕处理，与 RV64 的 {@code addw}/{@code mulw} 一致，
 * 因此不必特判。唯一保留的守卫是**除数为 0**——那不是化简的合法性守卫，
 * 是编译器自己别抛异常。
 */
public final class Constants {

    private Constants() {
    }

    public static IrConstant fold(IrInstruction instruction) {
        if (instruction instanceof BinaryOperator binary) {
            return foldBinary(binary.getOpType(), binary.getLhs(), binary.getRhs());
        }
        if (instruction instanceof CmpInst cmp) {
            return foldCmp(cmp.getCmpType(), cmp.getOpType(), cmp.getLhs(), cmp.getRhs());
        }
        if (instruction instanceof ZextInst zext) {
            Integer value = intOf(zext.getValue());
            return value == null ? null : IrIntValue.of(value);
        }
        if (instruction instanceof SitofpInst sitofp) {
            Integer value = intOf(sitofp.getValue());
            return value == null ? null : IrFloatValue.of(value);
        }
        if (instruction instanceof FptosiInst fptosi) {
            Float value = floatOf(fptosi.getValue());
            if (value == null || Float.isNaN(value)
                    || value >= 2147483648.0f || value <= -2147483649.0f) {
                return null;        // C 的越界转换是 UB，不冒险
            }
            return IrIntValue.of((int) (float) value);
        }
        return null;
    }

    private static IrConstant foldBinary(BinaryOperator.OpType op, IrValue lhs, IrValue rhs) {
        Integer a = intOf(lhs);
        Integer b = intOf(rhs);
        if (a != null && b != null) {
            return switch (op) {
                case ADD -> IrIntValue.of(a + b);
                case SUB -> IrIntValue.of(a - b);
                case MUL -> IrIntValue.of(a * b);
                case SDIV -> b == 0 ? null : IrIntValue.of(a / b);
                case SREM -> b == 0 ? null : IrIntValue.of(a % b);
                case AND -> IrIntValue.of(a & b);
                case OR -> IrIntValue.of(a | b);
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
        return IrFloatValue.of(result);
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
            return result == null ? null : IrBoolValue.of(result ? 1 : 0);
        }
        Float x = floatOf(lhs);
        Float y = floatOf(rhs);
        if (x == null || y == null) {
            return null;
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
        return result == null ? null : IrBoolValue.of(result ? 1 : 0);
    }

    public static Integer intOf(IrValue value) {
        if (value instanceof IrIntValue intValue) {
            return intValue.getValue();
        }
        if (value instanceof IrBoolValue boolValue) {
            return boolValue.getValue();
        }
        return null;
    }

    public static Float floatOf(IrValue value) {
        return value instanceof IrFloatValue floatValue ? floatValue.getValue() : null;
    }

    /**
     * 常量在哈希键里的表示：**按数值而非对象身份**。
     *
     * <p>GVN 与 SCCP 的格都靠它。写成对象身份会让 `add %a, 1` 与另一处的 `add %a, 1`
     * 编不到一个号上——静默失效，不报错。
     */
    public static Object valueKey(IrConstant constant) {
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