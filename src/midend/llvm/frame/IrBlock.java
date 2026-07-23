package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;

import java.util.ArrayList;

public class IrBlock extends IrValue {

    private IrInstruction head;
    private IrInstruction tail;
    private int size;

    public IrBlock(String name) {
        super(IrTypeFactory.getVoidType(), name);
    }

    public void addInstr(IrInstruction instruction) {
        instruction.setBlock(this);
        linkAtTail(instruction);
    }

    private void linkAtTail(IrInstruction instruction) {
        if (tail == null) {
            head = tail = instruction;
            instruction.setPrev(null);
            instruction.setNext(null);
        } else {
            instruction.setPrev(tail);
            instruction.setNext(null);
            tail.setNext(instruction);
            tail = instruction;
        }
        size++;
    }

    public IrInstruction getFirst() {
        return head;
    }

    public IrInstruction getLast() {
        return tail;
    }

    public boolean isEmpty() {
        return head == null;
    }

    public int size() {
        return size;
    }

    public ArrayList<IrInstruction> getInstructions() {
        ArrayList<IrInstruction> list = new ArrayList<>();
        for (IrInstruction cur = head; cur != null; cur = cur.getNext()) {
            list.add(cur);
        }
        return list;
    }

    public void fixLastStmtIsReturn(IrType type) {
        if (tail == null || !(tail instanceof RetInst)) {
            addInstr(new RetInst(type.zero()));
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(":\n");
        for (IrInstruction cur = head; cur != null; cur = cur.getNext()) {
            sb.append('\t').append(cur).append('\n');
        }
        return sb.toString();
    }
}