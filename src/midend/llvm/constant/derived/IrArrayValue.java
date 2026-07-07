package midend.llvm.constant.derived;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;

import java.util.ArrayList;

public class IrArrayValue extends IrConstant {
    private IrArrayType type;
    private ArrayList<IrConstant> values = new ArrayList<>();
    private boolean isEnd = false;

    public IrArrayValue(IrArrayType type) {
        this.type = type;
    }

    public void setEnd() {
        isEnd = true;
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
            isEnd = (values.size() == type.getLen() && ((IrArrayValue) values.getLast()).isEnd());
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
            array.setEnd();
        }
    }
}
