package midend.llvm.frame;

import midend.llvm.IrValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.type.IrType;
import midend.llvm.type.basic.IrVoidType;

import java.util.ArrayList;
import java.util.stream.Collectors;

public class IrFunction extends IrValue {
    private ArrayList<IrArgument> arguments;
    private ArrayList<IrBlock> blocks = new ArrayList<>();
    private boolean isLibrary = false;
    private boolean isVarArg = false;

    public IrFunction(IrType type, String name) {
        super(type, name);
    }

    public void setLibrary(boolean isLibrary) {
        this.isLibrary = isLibrary;
    }

    /**
     * 把函数体里所有指令的操作数清空，断开它对外部值的引用。
     *
     * <p><b>删函数之前必须调用它</b>：只把函数从 {@code module} 的列表里摘掉，
     * 它那些指令仍然挂在全局变量、常量的 use 链上。于是
     * {@code AliasAnalysis.neverWritten}（看到一条早已死掉的 store 就判定"被写过"）、
     * {@code GlobalLocalization}（以为全局还被别的函数用着）这些
     * <b>靠 use 链做全模块判断</b>的分析会被幽灵引用永久误导。
     */
    public void dropAllReferences() {
        for (IrBlock block : blocks) {
            for (IrInstruction instruction : block.getInstructions()) {
                for (int i = instruction.getOperandCount() - 1; i >= 0; i--) {
                    instruction.setOperand(i, null);
                }
            }
        }
    }

    public boolean isLibrary() {
        return isLibrary;
    }

    public void setVarArg(boolean isVarArg) {
        this.isVarArg = isVarArg;
    }

    public boolean isVarArg() {
        return isVarArg;
    }

    public void setArguments(ArrayList<IrArgument> arguments) {
        this.arguments = arguments;
    }

    public ArrayList<IrArgument> getArguments() {
        return arguments;
    }

    public void addBlock(IrBlock block) {
        blocks.add(block);
    }

    public ArrayList<IrBlock> getBlocks() {
        return blocks;
    }

    public String getSignature() {
        StringBuilder sb = new StringBuilder();
        sb.append(type).append(" (");
        sb.append(this.arguments.stream().map(arg -> arg.getType().toString()).
                collect(Collectors.joining(", ")));
        if (isVarArg) {
            sb.append(this.arguments.isEmpty() ? "..." : ", ...");
        }
        sb.append(")");
        return sb.toString();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (isLibrary) {
            sb.append("declare ").append(type).append(" ").append(name);
            sb.append("(");
            sb.append(this.arguments.stream().map(arg -> arg.getType().toString()).
                    collect(Collectors.joining(", ")));
            if (isVarArg) {
                sb.append(this.arguments.isEmpty() ? "..." : ", ...");
            }
            sb.append(")\n");
            return sb.toString();
        }
        sb.append("define dso_local ").append(type).append(" ").append(name);
        sb.append("(");
        sb.append(this.arguments.stream().map(IrArgument::toString).
                collect(Collectors.joining(", ")));
        sb.append(") {\n");
        for (IrBlock block: blocks) {
            sb.append(block);
        }
        sb.append("}\n");
        return sb.toString();
    }
}
