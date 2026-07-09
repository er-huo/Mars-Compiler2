package midend.llvm.type.basic;


import midend.llvm.type.IrType;

public class IrVoidType extends IrType {
    IrVoidType() {};

    @Override
    public String toString() {
        return "void";
    }
}
