package midend.visitor;

import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.type.IrType;
import midend.llvm.type.derived.IrArrayType;

import java.util.ArrayList;

public class VarInitializer extends IrValue {
    private IrArrayType type;
    private ArrayList<IrValue> values = new ArrayList<>();
    private boolean isEnd = false;

    public VarInitializer(IrArrayType type) {
        super(type, "anonymous");
        this.type = type;
    }

    public void setEnd() {
        isEnd = true;
    }

    public boolean isEnd() {
        return isEnd;
    }

    public void addBasicValue(IrValue value) {
        IrType elementType = type.getElementType();
        if (elementType.isArray()) {
            if (values.isEmpty() || ((VarInitializer)  values.getLast()).isEnd()) {
                VarInitializer element = new VarInitializer((IrArrayType) elementType);
                values.add(element);
                element.addBasicValue(value);
            }
            else {
                ((VarInitializer) values.getLast()).addBasicValue(value);
            }
            isEnd = (values.size() == type.getLen() && ((VarInitializer) values.getLast()).isEnd());
        }
        else {
            values.add(ExpVisitor.toTargetType(value, elementType));
            isEnd = (values.size() == type.getLen());
        }
    }

    public void addElementValue(IrValue value) {
        values.add(value);
        if (value instanceof VarInitializer varInitializer) {
            varInitializer.setEnd();
        }
    }

    public void fillWithZero() {
        int len = type.getLen();
        IrType elementType = type.getElementType();
        if (elementType.isArray()) {
            for (int i = 0; i < len; i++) {
                if (i >= values.size()) {
                    VarInitializer varInitializer = new VarInitializer((IrArrayType) elementType);
                    values.add(varInitializer);
                }
                ((VarInitializer) values.get(i)).fillWithZero();
            }
        }
        else {
            while (values.size() < type.getLen()) {
                values.add(elementType.zero());
            }
        }
    }

    public void storeValue(IrValue value, ArrayList<IrValue> index) {
        IrType elementType = type.getElementType();
        for (int i = 0; i < type.getLen(); i++) {
            ArrayList<IrValue> nxt = new ArrayList<>(index);
            nxt.add(new IrIntValue(i));
            if (elementType.isArray()) {
                ((VarInitializer) values.get(i)).storeValue(value, nxt);
            }
            else {
                GepInst gepInst = IrBuilder.generateGepInst(value, nxt);
                IrBuilder.generateStoreInstr(gepInst, ExpVisitor.toTargetType(values.get(i), elementType));
            }
        }
    }
}
