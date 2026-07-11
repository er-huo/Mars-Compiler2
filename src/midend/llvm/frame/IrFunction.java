package midend.llvm.frame;

import midend.llvm.IrValue;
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

    public void fixLastStmtIsReturn() {
        if (type instanceof IrVoidType) {
            blocks.getLast().fixLastStmtIsReturn();
        }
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
