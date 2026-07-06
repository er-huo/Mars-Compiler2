package midend.llvm.constant.basic;

import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.type.derived.IrArrayType;

import java.util.ArrayList;
import java.util.StringJoiner;

public class IrConstantArray extends IrConstant {
    private final ArrayList<IrConstant> constants = new ArrayList<>();
    private IrArrayType arrayType;

    public IrConstantArray(IrArrayType irArrayType) {
        this.arrayType = irArrayType;
    }

    public void addElement(IrConstant constant) {
        constants.add(constant);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        StringJoiner sj = new StringJoiner(", ");
        sb.append(arrayType).append(" [");
        for (IrConstant constant : constants) {
            sj.add(constant.toString());
        }
        sb.append(sj);
        sb.append("]");
        return sb.toString();
    }

}
