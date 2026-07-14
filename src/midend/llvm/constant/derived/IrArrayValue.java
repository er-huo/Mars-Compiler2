package midend.llvm.constant.derived;

import midend.llvm.constant.IrConstant;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;

import java.util.ArrayList;
import java.util.Queue;

public class IrArrayValue extends IrConstant {
    private IrArrayType type;
    private ArrayList<IrConstant> values = new ArrayList<>();
    private boolean isEnd = false;

    public IrArrayValue(IrArrayType type) {
        super(type, "anonymous");
        this.type = type;
    }

    public void setEnd() {
        isEnd = true;
    }

    public boolean isEnd() {
        return isEnd;
    }

    public ArrayList<IrConstant> getValues() {
        return values;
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

    public IrConstant getBasicValue(Queue<Integer> index) {
        int tmp = index.poll();
        if (tmp >= values.size()) {
            IrType elementType = type.getElementType();
            while (elementType.isArray()) {
                elementType = ((IrArrayType) elementType).getElementType();
            }
            return elementType.zero();
        }
        if (index.isEmpty()) {
            return values.get(tmp);
        }
        return ((IrArrayValue) values.get(tmp)).getBasicValue(index);
    }

    public void addElementValue(IrConstant constant) {
        values.add(constant);
        if (constant instanceof IrArrayValue array) {
            array.setEnd();
        }
    }

    @Override
    public String toString() {
        if (values.isEmpty()) {
            return type + " zeroinitializer";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(type).append(' ').append('[');
        IrType elementType = type.getElementType();
        for (int i = 0; i < type.getLen(); i++) {
            if (i < values.size()) {
                sb.append(values.get(i));
            }
            else if (elementType.isArray()) {
                sb.append(elementType).append(" zeroinitializer");
            }
            else {
                sb.append(elementType.zero());
            }
            if (i + 1 != type.getLen()) {
                sb.append(", ");
            }
        }
        sb.append(']');
        return sb.toString();
    }
}
