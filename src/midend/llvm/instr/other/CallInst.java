package midend.llvm.instr.other;

import midend.llvm.IrValue;
import midend.llvm.frame.IrFunction;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.basic.IrVoidType;

import java.util.ArrayList;

public class CallInst extends IrInstruction {
    private IrFunction function;

    public CallInst(String name, IrFunction irFunction, ArrayList<IrValue> paras) {
        super(irFunction.getType(), name);
        this.function = irFunction;
        for (IrValue para : paras) {
            addOperand(para);
        }
    }

    public IrFunction getFunction() {
        return function;
    }

    public ArrayList<IrValue> getParas() {
        ArrayList<IrValue> paras = new ArrayList<>();
        for (int i = 0; i < getOperandCount(); i++) {
            paras.add(getOperand(i));
        }
        return paras;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();

        if (!(getType() instanceof IrVoidType)) {
            sb.append(getName()).append(" = ");
        }
        sb.append("call ");
        if (function.isVarArg()) {
            sb.append(function.getSignature()).append(" ");
        }
        else {
            sb.append(getType()).append(" ");
        }
        sb.append(function.getName());
        sb.append("(");
        ArrayList<IrValue> paras = getParas();
        for (int i = 0; i < paras.size(); i++) {
            if (i > 0) sb.append(", ");
            IrValue para = paras.get(i);
            sb.append(para.getType()).append(" ").append(para.getName());
        }
        sb.append(")");

        return sb.toString();
    }

}
