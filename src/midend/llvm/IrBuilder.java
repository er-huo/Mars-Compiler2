package midend.llvm;

import frontend.lexer.TokenType;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.global.IrGlobalString;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.cal.*;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import midend.llvm.type.IrType;

import java.util.ArrayList;
import java.util.Stack;

public class IrBuilder {
    private static IrModule irModule = new IrModule();
    private static NameAllocator nameAllocator = NameAllocator.getInstance();

    private static IrFunction curFunction;
    private static IrBlock curBlock;

    private static Stack<IrBlock> continueStk = new Stack<>();
    private static Stack<IrBlock> breakStk = new Stack<>();

    public static void setCurBlock(IrBlock block) {
        IrBuilder.curBlock = block;
    }

    public static void fixLastStmtIsReturn() {
        curBlock.fixLastStmtIsReturn(curFunction.getType());
    }

    public static void pushContinueStk(IrBlock block) {
        continueStk.push(block);
    }

    public static void pushBreakStk(IrBlock block) {
        breakStk.push(block);
    }

    public static IrBlock getTopContinueBlock() {
        return continueStk.peek();
    }

    public static IrBlock getTopBreakBlock() {
        return breakStk.peek();
    }

    public static void popContinueStk() {
        continueStk.pop();
    }

    public static void popBreakStk() {
        breakStk.pop();
    }

    public static IrGlobalValue generateGlobalValue(IrType type, IrConstant value) {
        IrGlobalValue globalValue = new IrGlobalValue(type, nameAllocator.getGlobalName(), value);
        irModule.addGlobalValue(globalValue);
        return globalValue;
    }

    public static IrArgument generateArgument(IrType type) {
        return new IrArgument(type, nameAllocator.getLocalName());
    }

    public static IrFunction generateFunc(IrType type, String name) {
        IrFunction function = new IrFunction(type, nameAllocator.getFuncName(name));
        irModule.addFunction(function);
        curFunction = function;
        curBlock = generateBlock();
        return function;
    }

    public static void registerLibFunction(IrFunction function) {
        irModule.addFunction(function);
    }

    public static IrGlobalString generateGlobalString(String raw) {
        IrGlobalString globalString = new IrGlobalString(nameAllocator.getStringName(), raw);
        irModule.addGlobalString(globalString);
        return globalString;
    }

    public static GepInst generateStringGepInst(IrGlobalString globalString) {
        ArrayList<IrValue> index = new ArrayList<>();
        index.add(new IrIntValue(0));
        GepInst gepInst = new GepInst(nameAllocator.getLocalName(), globalString, index, true);
        curBlock.addInstr(gepInst);
        return gepInst;
    }

    public static IrBlock generateBlock() {
        IrBlock block = new IrBlock(nameAllocator.getBlockName());
        curFunction.addBlock(block);
        return block;
    }

    public static AllocaInst generateAllocaInst(IrType type) {
        AllocaInst allocaInst = new AllocaInst(type, nameAllocator.getLocalName());
        IrBlock block = curFunction.getBlocks().getFirst();
        block.insertAfterLastAlloca(allocaInst);
        return allocaInst;
    }

    public static FptosiInst generateFptosiInst(IrType type, IrValue value) {
        FptosiInst fptosiInst = new FptosiInst(type, nameAllocator.getLocalName(), value);
        curBlock.addInstr(fptosiInst);
        return fptosiInst;
    }

    public static SitofpInst generateSitofpInst(IrType type, IrValue value) {
        SitofpInst sitofpInst = new SitofpInst(type, nameAllocator.getLocalName(), value);
        curBlock.addInstr(sitofpInst);
        return  sitofpInst;
    }

    public static CmpInst generateCmpInst(TokenType type, IrValue lhs, IrValue rhs) {
        CmpInst cmpInst = new CmpInst(nameAllocator.getLocalName(), type, lhs, rhs);
        curBlock.addInstr(cmpInst);
        return cmpInst;
    }

    public static ZextInst generateZextInst(IrType type, IrValue value) {
        ZextInst zextInst = new ZextInst(type, nameAllocator.getLocalName(), value);
        curBlock.addInstr(zextInst);
        return zextInst;
    }

    public static BinaryOperator generateBinaryOperator(TokenType type, IrValue lhs, IrValue rhs) {
        BinaryOperator binaryOperator = new BinaryOperator(nameAllocator.getLocalName(), type, lhs, rhs);
        curBlock.addInstr(binaryOperator);
        return binaryOperator;
    }

    public static LoadInst generateLoadInstr(IrValue pointer) {
        LoadInst loadInst = new LoadInst(nameAllocator.getLocalName(), pointer);
        curBlock.addInstr(loadInst);
        return loadInst;
    }

    public static GepInst generateGepInst(IrValue pointer, ArrayList<IrValue> index) {
        GepInst gepInst = new GepInst(nameAllocator.getLocalName(), pointer, index, true);
        curBlock.addInstr(gepInst);
        return gepInst;
    }

    public static GepInst generatePtrGepInst(IrValue pointer, ArrayList<IrValue> index) {
        GepInst gepInst = new GepInst(nameAllocator.getLocalName(), pointer, index, false);
        curBlock.addInstr(gepInst);
        return gepInst;
    }

    public static CallInst generateCallInst(IrFunction function, ArrayList<IrValue> params) {
        CallInst callInst = new CallInst(nameAllocator.getLocalName(), function, params);
        curBlock.addInstr(callInst);
        return callInst;
    }

    public static void generateStoreInstr(IrValue addr, IrValue value) {
        StoreInst storeInst = new StoreInst(addr, value);
        curBlock.addInstr(storeInst);
    }

    public static void generateBrInst(IrValue cond, IrBlock trueBlock, IrBlock falseBlock) {
        BrInst brInst = new BrInst(cond, trueBlock, falseBlock);
        curBlock.addInstr(brInst);
    }

    public static void generateJumpInstr(IrBlock block) {
        JumpInst jumpInst = new JumpInst(block);
        curBlock.addInstr(jumpInst);
    }

    public static void generateRetInst(IrValue value) {
        RetInst retInst = new RetInst(value);
        curBlock.addInstr(retInst);
    }

    public static IrModule getIrModule() {
        return irModule;
    }

    public static IrFunction getCurFunction() {
        return curFunction;
    }
}
