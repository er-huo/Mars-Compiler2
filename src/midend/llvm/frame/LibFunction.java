package midend.llvm.frame;

import midend.llvm.IrBuilder;
import midend.llvm.type.IrType;
import midend.llvm.type.IrTypeFactory;
import midend.symbol.Symbol;
import midend.symbol.SymbolManager;

import java.util.ArrayList;

public class LibFunction {
    public static final String STARTTIME = "starttime";
    public static final String STOPTIME = "stoptime";
    public static final String PUTF = "putf";

    public static void registerAll() {
        IrType i32 = IrTypeFactory.getIntType();
        IrType f32 = IrTypeFactory.getFloatType();
        IrType voidTy = IrTypeFactory.getVoidType();
        IrType i32Ptr = IrTypeFactory.getPointerType(i32);
        IrType f32Ptr = IrTypeFactory.getPointerType(f32);
        IrType i8Ptr = IrTypeFactory.getPointerType(IrTypeFactory.getByteType());

        register("getint", "getint", i32, false);
        register("getch", "getch", i32, false);
        register("getfloat", "getfloat", f32, false);
        register("getarray", "getarray", i32, false, i32Ptr);
        register("getfarray", "getfarray", i32, false, f32Ptr);
        register("putint", "putint", voidTy, false, i32);
        register("putch", "putch", voidTy, false, i32);
        register("putfloat", "putfloat", voidTy, false, f32);
        register("putarray", "putarray", voidTy, false, i32, i32Ptr);
        register("putfarray", "putfarray", voidTy, false, i32, f32Ptr);

        register(STARTTIME, "_sysy_starttime", voidTy, false, i32);
        register(STOPTIME, "_sysy_stoptime", voidTy, false, i32);

        register(PUTF, "putf", voidTy, true, i8Ptr);
    }

    private static void register(String symbolName, String irName, IrType retType,
                                 boolean isVarArg, IrType... paramTypes) {
        IrFunction function = new IrFunction(retType, "@" + irName);
        function.setLibrary(true);
        function.setVarArg(isVarArg);

        ArrayList<IrArgument> arguments = new ArrayList<>();
        for (IrType paramType: paramTypes) {
            arguments.add(IrBuilder.generateArgument(paramType));
        }
        function.setArguments(arguments);

        IrBuilder.registerLibFunction(function);

        Symbol symbol = new Symbol(symbolName);
        symbol.setIrValue(function);
        SymbolManager.addSymbol(symbol);
    }
}
