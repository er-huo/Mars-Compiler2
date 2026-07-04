package frontend.ir.type.func;

import frontend.ir.type.Type;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FunctionType extends Type {
    private final Type returnType;
    private final ArrayList<Type> paraTypes;

    public FunctionType(Type returnType) {
        this(returnType, new ArrayList<>());
    }

    public FunctionType(Type returnType, List<Type> paraTypes) {
        this.returnType = returnType;
        this.paraTypes = new ArrayList<>();
        if (paraTypes != null) {
            this.paraTypes.addAll(paraTypes);
        }
    }

    public Type getReturnType() {
        return returnType;
    }

    public List<Type> getParaTypes() {
        return Collections.unmodifiableList(paraTypes);
    }

    public int getParamCount() {
        return paraTypes.size();
    }

    public void addParaType(Type paraType) {
        paraTypes.add(paraType);
    }

    @Override
    public boolean isFunction() {
        return true;
    }

    public boolean matchArgs(List<Type> argTypes) {
        if (argTypes == null || argTypes.size() != paraTypes.size()) {
            return false;
        }
        for (int i = 0; i < paraTypes.size(); i++) {
            Type paraType = paraTypes.get(i);
            Type argType = argTypes.get(i);
            if (!paraType.canAssignFrom(argType)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int getSizeOf() {
        throw new UnsupportedOperationException("function type has no size");
    }

    @Override
    public int getAlignOf() {
        throw new UnsupportedOperationException("function type has no alignment");
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(returnType).append(" (");
        for (int i = 0; i < paraTypes.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(paraTypes.get(i));
        }
        sb.append(')');
        return sb.toString();
    }
}
