package midend.llvm;

import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.type.IrType;

import java.util.ArrayList;

public class IrBuilder {
    private static IrModule irModule = new IrModule();
    private static NameAllocator nameAllocator = NameAllocator.getInstance();

    private static IrFunction curFunction;
    private static IrBlock curBlock;

    public static IrGlobalValue generateGlobalValue(IrType type, IrConstant value) {
        IrGlobalValue globalValue = new IrGlobalValue(type, nameAllocator.getGlobalName(), value);
        irModule.addGlobalValue(globalValue);
        return globalValue;
    }

    public static IrArgument generateArgument(IrType type) {
        return new IrArgument(type, nameAllocator.getLocalName());
    }

    public static IrFunction generateFunc(IrType type, String name, ArrayList<IrArgument> arguments) {
        IrFunction function = new IrFunction(type, nameAllocator.getFuncName(name), arguments);
        irModule.addFunction(function);
        curFunction = function;
        curBlock = generateBlock();
        return function;
    }

    public static IrBlock generateBlock() {
        IrBlock block = new IrBlock(nameAllocator.getBlockName());
        curFunction.addBlock(block);
        return block;
    }

    public static IrModule getIrModule() {
        return irModule;
    }
}
