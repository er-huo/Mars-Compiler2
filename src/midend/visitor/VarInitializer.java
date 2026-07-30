package midend.visitor;

import midend.llvm.IrBuilder;
import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrFloatValue;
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

    public void storeValue(IrValue value, ArrayList<IrValue> index) {
        IrType elementType = type.getElementType();
        for (int i = 0; i < values.size(); i++) {
            ArrayList<IrValue> nxt = new ArrayList<>(index);
            nxt.add(IrIntValue.of(i));
            if (elementType.isArray()) {
                ((VarInitializer) values.get(i)).storeValue(value, nxt);
            }
            else if (!isZeroLiteral(values.get(i))) {
                GepInst gepInst = IrBuilder.generateGepInst(value, nxt);
                IrBuilder.generateStoreInstr(gepInst, ExpVisitor.toTargetType(values.get(i), elementType));
            }
        }
    }

    /**
     * 按<b>展平顺序</b>列出每个标量元素的最终值，没写到的位置补零。
     *
     * <p>给"小数组直接摊成直线 store"用：数组本身是未初始化内存，
     * 所以补的零也得真写进去，不能像 {@link #storeValue} 那样跳过——
     * 那里的零是靠前面的置零循环兜底的。
     */
    public ArrayList<IrValue> flatten(IrType elementType) {
        ArrayList<IrValue> flat = new ArrayList<>();
        collect(flat, elementType);
        return flat;
    }

    private void collect(ArrayList<IrValue> flat, IrType scalarType) {
        IrType elementType = type.getElementType();
        int perElement = scalarCount(elementType);
        for (int i = 0; i < type.getLen(); i++) {
            IrValue value = i < values.size() ? values.get(i) : null;
            if (elementType.isArray()) {
                if (value instanceof VarInitializer nested) {
                    nested.collect(flat, scalarType);
                } else {
                    for (int k = 0; k < perElement; k++) {
                        flat.add(scalarType.zero());
                    }
                }
            } else {
                flat.add(value == null ? scalarType.zero()
                        : ExpVisitor.toTargetType(value, elementType));
            }
        }
    }

    private static int scalarCount(IrType type) {
        int count = 1;
        IrType current = type;
        while (current.isArray()) {
            IrArrayType array = (IrArrayType) current;
            count *= array.getLen();
            current = array.getElementType();
        }
        return count;
    }

    private static boolean isZeroLiteral(IrValue value) {
        if (value instanceof IrIntValue intValue) {
            return intValue.getValue() == 0;
        }
        if (value instanceof IrFloatValue floatValue) {
            return floatValue.getValue() == 0.0f;
        }
        return false;
    }
}
