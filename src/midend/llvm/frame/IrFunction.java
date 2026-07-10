package midend.llvm.frame;

import frontend.ast.block.Block;
import midend.llvm.IrValue;
import midend.llvm.type.IrType;

import java.util.ArrayList;
import java.util.stream.Collectors;

public class IrFunction extends IrValue {
    private ArrayList<IrArgument> arguments;
    private ArrayList<IrBlock> blocks = new ArrayList<>();

    public IrFunction(IrType type, String name, ArrayList<IrArgument> arguments) {
        super(type, name);
        this.arguments = arguments;
    }

    public void addBlock(IrBlock block) {
        blocks.add(block);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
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
