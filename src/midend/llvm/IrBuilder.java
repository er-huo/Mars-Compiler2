package midend.llvm;

import midend.llvm.constant.IrConstant;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.type.IrType;

public class IrBuilder {
   private static IrModule irModule = new IrModule();
   private static NameAllocator nameAllocator = NameAllocator.getInstance();

    public static IrGlobalValue generateGlobalValue(IrType type, IrConstant value) {
        IrGlobalValue globalValue = new IrGlobalValue(type, nameAllocator.getGlobalName(), value);
        irModule.addGlobalValue(globalValue);
        return globalValue;
    }

    public static IrModule getIrModule() {
        return irModule;
    }
}
