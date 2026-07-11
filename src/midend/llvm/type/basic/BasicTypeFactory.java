package midend.llvm.type.basic;

public class BasicTypeFactory {

    private static final IrIntType INT_TYPE = new IrIntType();
    private static final IrFloatType FLOAT_TYPE = new IrFloatType();
    private static final IrBoolType BOOL_TYPE = new IrBoolType();
    private static final IrByteType BYTE_TYPE = new IrByteType();
    private static final IrVoidType VOID_TYPE = new IrVoidType();

    private BasicTypeFactory() {}

    public static IrIntType getIntType() {
        return INT_TYPE;
    }

    public static IrFloatType getFloatType() {
        return FLOAT_TYPE;
    }

    public static IrBoolType getBoolType() {
        return BOOL_TYPE;
    }

    public static IrByteType getByteType() {
        return BYTE_TYPE;
    }

    public static IrVoidType getVoidType() {
        return VOID_TYPE;
    }
}
