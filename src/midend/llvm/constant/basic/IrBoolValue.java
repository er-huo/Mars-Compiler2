package midend.llvm.constant.basic;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrTypeFactory;

/** i1 字面量。按值单例，理由见 {@link IrIntValue}。 */
public final class IrBoolValue extends IrConstant {

    private static final IrBoolValue FALSE = new IrBoolValue(0);
    private static final IrBoolValue TRUE = new IrBoolValue(1);

    private final int value;

    private IrBoolValue(int value) {
        super(IrTypeFactory.getBoolType(), String.valueOf(value));
        this.value = value;
    }

    public static IrBoolValue of(int value) {
        return value == 0 ? FALSE : TRUE;
    }

    public int getValue() {
        return value;
    }

    @Override
    public String toString() {
        return type + " " + value;
    }
}
