package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * float 字面量。按值单例，理由见 {@link IrIntValue}。
 *
 * <p>缓存键用 {@code floatToRawIntBits} 而不是 {@code float} 本身：
 * 这样 {@code +0.0f} 与 {@code -0.0f} 是<b>两个</b>常量（位模式不同，不可混同），
 * 不同载荷的 NaN 也各自独立。
 */
public final class IrFloatValue extends IrConstant {

    private static final Map<Integer, IrFloatValue> CACHE = new HashMap<>();

    private final float value;

    private IrFloatValue(float value) {
        super(IrTypeFactory.getFloatType(), toHexString(value));
        this.value = value;
    }

    public static IrFloatValue of(float value) {
        return CACHE.computeIfAbsent(Float.floatToRawIntBits(value), bits -> new IrFloatValue(value));
    }

    public float getValue() {
        return value;
    }

    public static String toHexString(float value) {
        long bits = Double.doubleToLongBits(value);
        return String.format("0x%016X", bits);
    }

    @Override
    public String toString() {
        return type + " " + name;
    }
}
