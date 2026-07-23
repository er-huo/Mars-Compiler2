package midend.llvm.instr;

import midend.llvm.User;
import midend.llvm.frame.IrBlock;
import midend.llvm.type.IrType;

public class IrInstruction extends User {

    private IrInstruction prev;
    private IrInstruction next;
    private IrBlock block;

    public IrInstruction(IrType type, String name) {
        super(type, name);
    }

    public IrInstruction getPrev() {
        return prev;
    }

    public void setPrev(IrInstruction prev) {
        this.prev = prev;
    }

    public IrInstruction getNext() {
        return next;
    }

    public void setNext(IrInstruction next) {
        this.next = next;
    }

    public IrBlock getBlock() {
        return block;
    }

    public void setBlock(IrBlock block) {
        this.block = block;
    }
}