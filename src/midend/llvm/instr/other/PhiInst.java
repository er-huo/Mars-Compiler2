package midend.llvm.instr.other;

import midend.llvm.IrValue;
import midend.llvm.frame.IrBlock;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;

import java.util.ArrayList;

public class PhiInst extends IrInstruction {
    public PhiInst(IrType type, String name) {
        super(type, name);
    }

    public void addIncoming(IrValue value, IrBlock block) {
        addOperand(value);
        addOperand(block);
    }

    public int getIncomingCount() {
        return getOperandCount() / 2;
    }

    public IrValue getIncomingValue(int i) {
        return getOperand(2 * i);
    }

    public IrBlock getIncomingBlock(int i) {
        return (IrBlock) getOperand(2 * i + 1);
    }

    public IrValue getIncomingValueFor(IrBlock block) {
        for (int i = 0; i < getIncomingCount(); i++) {
            if (getIncomingBlock(i) == block) {
                return getIncomingValue(i);
            }
        }
        return null;
    }

    public ArrayList<IrBlock> getIncomingBlocks() {
        ArrayList<IrBlock> blocks = new ArrayList<>();
        for (int i = 0; i < getIncomingCount(); i++) {
            blocks.add(getIncomingBlock(i));
        }
        return blocks;
    }

    public boolean removeIncoming(IrBlock block) {
        boolean removed = false;
        for (int i = getIncomingCount() - 1; i >= 0; i--) {
            if (getIncomingBlock(i) == block) {
                removeOperandAt(2 * i + 1);
                removeOperandAt(2 * i);
                removed = true;
            }
        }
        return removed;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(" = phi ").append(type).append(" ");
        for (int i = 0; i < getIncomingCount(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("[").append(getIncomingValue(i).getName())
                    .append(", %").append(getIncomingBlock(i).getName()).append("]");
        }
        return sb.toString();
    }
}