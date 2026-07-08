package midend.llvm.constant.derived;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;
import midend.llvm.type.basic.IrFloatType;
import midend.llvm.type.basic.IrIntType;
import midend.llvm.type.derived.IrArrayType;

import java.util.ArrayList;
import java.util.StringJoiner;

public class IrArrayValue extends IrConstant {
    private IrArrayType type;
    private ArrayList<IrConstant> values = new ArrayList<>();
    private boolean isEnd = false;

    public IrArrayValue(IrArrayType type) {
        super(type);
        this.type = type;
    }

    public void addIrConstant(IrConstant constant) {
        values.add(constant);
    }

    public void setEnd(boolean end) {
        isEnd = end;
    }

    public void checkAndFulfillZero() {
        int curSize = values.size();
        for (IrConstant constant : values) {
            if (constant instanceof IrArrayValue irArrayValue) {
                irArrayValue.checkAndFulfillZero();
            }
        }
        int requireSize = type.getLen();
        for (int i = 1; i <= requireSize - curSize; i++) {
            if (type.getElementType() instanceof IrIntType irIntType) {
                values.add(irIntType.ZERO());
            } else if (type.getElementType() instanceof IrFloatType irFloatType) {
                values.add(irFloatType.ZERO());
            } else if (type.getElementType() instanceof IrArrayType irArrayType){
                values.add(irArrayType.ZERO());
            } else {
                throw new RuntimeException("Unknow array init type!!!");
            }
        }

    }

    public boolean isEnd() {
        return isEnd;
    }

    public void addBasicValue(IrConstant constant) {
        IrType elementType = type.getElementType();
        if (elementType.isArray()) {
            if (values.isEmpty() || ((IrArrayValue)  values.getLast()).isEnd()) {
                IrArrayValue element = new IrArrayValue((IrArrayType) elementType);
                values.add(element);
                element.addBasicValue(constant);
            }
            else {
                ((IrArrayValue) values.getLast()).addBasicValue(constant);
            }
            isEnd = values.size() == type.getLen() && ((IrArrayValue) values.getLast()).isEnd();
        }
        else {
            if (elementType.isInt()) {
                values.add(IrConstant.toIntValue(constant));
            }
            else {
                values.add(IrConstant.toFloatValue(constant));
            }
            isEnd = (values.size() == type.getLen());
        }
    }

    public void addElementValue(IrConstant constant) {
        values.add(constant);
        if (constant instanceof IrArrayValue array) {
            array.setEnd(true);
        }
    }



    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getIrType()).append("[ ");
        StringJoiner sj = new StringJoiner(", ");
        for (IrConstant constant : values) {
            sj.add(constant.toString());
        }
        sb.append(sj);
        sb.append(" ]");
        return sb.toString();
    }
}
