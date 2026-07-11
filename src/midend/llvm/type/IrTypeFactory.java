package midend.llvm.type;

import midend.llvm.type.basic.*;
import midend.llvm.type.derived.DerivedTypeFactory;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;

public class IrTypeFactory {

    private IrTypeFactory() {}

    public static IrIntType getIntType() {
        return BasicTypeFactory.getIntType();
    }

    public static IrFloatType getFloatType() {
        return BasicTypeFactory.getFloatType();
    }

    public static IrBoolType getBoolType() {
        return BasicTypeFactory.getBoolType();
    }

    public static IrByteType getByteType() {
        return BasicTypeFactory.getByteType();
    }

    public static IrVoidType getVoidType() {
        return BasicTypeFactory.getVoidType();
    }

    public static IrArrayType getArrayType(IrType elementType, int len) {
        return DerivedTypeFactory.getArrayType(elementType, len);
    }

    public static IrPointerType getPointerType(IrType referenceType) {
        return DerivedTypeFactory.getPointerType(referenceType);
    }
}
