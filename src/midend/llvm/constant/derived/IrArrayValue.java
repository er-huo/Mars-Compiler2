package midend.llvm.constant.derived;

import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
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
        if (index.size() == 1) {
            return values.get(index.peek());
        }
        else {
            int tmp = index.poll();
            return ((IrArrayValue) values.get(tmp)).getBasicValue(index);
        }
    }

    public void addElementValue(IrConstant constant) {
        values.add(constant);
        if (constant instanceof IrArrayValue array) {
            array.setEnd();
        }
    }

    public void fillWithZero() {
        int len = type.getLen();
        IrType elementType = type.getElementType();
        if (elementType.isArray()) {
            for (int i = 0; i < len; i++) {
                if (i >= values.size()) {
                    values.add(new IrArrayValue((IrArrayType) elementType));
                }
                ((IrArrayValue) values.get(i)).fillWithZero();
            }
        }
        else {
            while (values.size() < type.getLen()) {
                if (elementType.isInt()) {
                    values.add(new IrIntValue(0));
                }
                else {
                    values.add(new IrFloatValue(0));
                }
            }
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(type).append(' ').append('[');
        for (int i = 0; i < type.getLen(); i++) {
            sb.append(values.get(i));
            if (i + 1 != type.getLen()) {
                sb.append(", ");
            }
        }
        sb.append(']');
        return sb.toString();
    }
}
