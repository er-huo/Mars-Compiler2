package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.Use;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.memory.AllocaInst;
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

    public ArrayList<IrBlock> getSuccessors() {
        ArrayList<IrBlock> result = new ArrayList<>();
        if (tail instanceof BrInst br) {
            result.add(br.getTrueBlock());
            result.add(br.getFalseBlock());
        } else if (tail instanceof JumpInst jump) {
            result.add(jump.getTargetBlock());
        }
        return result;
    }

    public ArrayList<IrBlock> getPredecessors() {
        ArrayList<IrBlock> result = new ArrayList<>();
        for (Use use : getUses()) {
            if (use.getUser() instanceof BrInst || use.getUser() instanceof JumpInst) {
                IrBlock predecessor = ((IrInstruction) use.getUser()).getBlock();
                if (predecessor != null && !result.contains(predecessor)) {
                    result.add(predecessor);
                }
            }
        }
        return result;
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

    public void linkAtHead(IrInstruction instruction) {
        instruction.setBlock(this);
        if (head == null) {
            head = tail = instruction;
            instruction.setPrev(null);
            instruction.setNext(null);
        }
        else {
            instruction.setPrev(null);
            instruction.setNext(head);
            head.setPrev(instruction);
            head = instruction;
        }
        size++;
    }

    /**
     * 把 alloca 追加到本块已有 alloca 序列之后（第一条非 alloca 指令之前），
     * 使多个 alloca 保持声明顺序聚在块首。块为空时等价于挂到头部。
     */
    public void insertAfterLastAlloca(IrInstruction instruction) {
        IrInstruction anchor = null;
        for (IrInstruction cur = head; cur instanceof AllocaInst; cur = cur.getNext()) {
            anchor = cur;
        }
        if (anchor == null) {
            linkAtHead(instruction);
            return;
        }
        instruction.setBlock(this);
        IrInstruction after = anchor.getNext();
        instruction.setPrev(anchor);
        instruction.setNext(after);
        anchor.setNext(instruction);
        if (after == null) {
            tail = instruction;
        } else {
            after.setPrev(instruction);
        }
        size++;
    }

    public IrInstruction getFirst() {
        return head;
    }

    public void insertBefore(IrInstruction anchor, IrInstruction instruction) {
        instruction.setBlock(this);
        IrInstruction previous = anchor.getPrev();
        instruction.setPrev(previous);
        instruction.setNext(anchor);
        anchor.setPrev(instruction);
        if (previous == null) {
            head = instruction;
        } else {
            previous.setNext(instruction);
        }
        size++;
    }

    public void removeInstr(IrInstruction instruction) {
        IrInstruction prev = instruction.getPrev();
        IrInstruction next = instruction.getNext();
        if (prev == null) {
            head = next;
        } else {
            prev.setNext(next);
        }
        if (next == null) {
            tail = prev;
        } else {
            next.setPrev(prev);
        }
        instruction.setPrev(null);
        instruction.setNext(null);
        size--;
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