package backend.lower;

import backend.riscv.FloatRegister;
import backend.riscv.FrameObject;
import backend.riscv.Imm;
import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.frame.RiscvModule;
import backend.riscv.frame.StackFrame;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;
import backend.riscv.VirtReg;
import backend.riscv.data.RiscvArray;
import backend.riscv.data.RiscvAsciz;
import backend.riscv.data.RiscvWord;
import backend.riscv.text.RiscvBinary;
import backend.riscv.text.RiscvBranch;
import backend.riscv.text.RiscvCall;
import backend.riscv.text.RiscvCompareBranch;
import backend.riscv.text.RiscvConvert;
import backend.riscv.text.RiscvFcvtDS;
import backend.riscv.text.RiscvFloat;
import backend.riscv.text.RiscvFloatCmp;
import backend.riscv.text.RiscvFloatMem;
import backend.riscv.text.RiscvFloatMv;
import backend.riscv.text.RiscvJump;
import backend.riscv.text.RiscvMem;
import backend.riscv.text.RiscvRet;
import backend.riscv.text.RiscvText;
import backend.riscv.text.RiscvUnary;
import backend.riscv.text.fake.FrameAddr;
import backend.riscv.text.fake.La;
import backend.riscv.text.fake.Li;
import backend.riscv.text.fake.Mv;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrBoolValue;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.constant.derived.IrArrayValue;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import midend.llvm.global.IrGlobalString;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.instr.IrInstruction;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.branch.JumpInst;
import midend.llvm.instr.branch.RetInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;
import midend.llvm.instr.cal.FptosiInst;
import midend.llvm.instr.cal.SitofpInst;
import midend.llvm.instr.cal.ZextInst;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.instr.memory.GepInst;
import midend.llvm.instr.memory.LoadInst;
import midend.llvm.instr.memory.StoreInst;
import midend.llvm.instr.other.CallInst;
import midend.llvm.instr.other.PhiInst;
import midend.llvm.type.IrType;
import midend.llvm.type.basic.IrVoidType;
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Translator {

    private final boolean optimize;

    public Translator(boolean optimize) {
        this.optimize = optimize;
    }

    private static final Register[] INT_ARG_REGS = {
            Register.A0, Register.A1, Register.A2, Register.A3,
            Register.A4, Register.A5, Register.A6, Register.A7
    };
    private static final FloatRegister[] FLOAT_ARG_REGS = {
            FloatRegister.FA0, FloatRegister.FA1, FloatRegister.FA2, FloatRegister.FA3,
            FloatRegister.FA4, FloatRegister.FA5, FloatRegister.FA6, FloatRegister.FA7
    };

    private static final Reg ZERO = PhysReg.of(Register.ZERO);
    private static final Reg SP = PhysReg.of(Register.SP);

    private RiscvModule module;
    private RiscvFunction curFunction;
    private RiscvBlock curBlock;
    private RiscvBlock curEpilogue;

    private final InstructionSelector selector = new InstructionSelector(this);

    private final Map<IrValue, Reg> valueReg = new HashMap<>();
    private final Map<IrBlock, RiscvBlock> blockMap = new LinkedHashMap<>();
    private final Map<AllocaInst, FrameObject> allocaObjects = new HashMap<>();

    private final Map<IrValue, Reg> globalAddress = new HashMap<>();
    private final List<RiscvText> entryPreamble = new ArrayList<>();

    private int splitCounter = 0;

    public RiscvModule translate(IrModule irModule) {
        module = new RiscvModule();

        for (IrGlobalString string : irModule.getGlobalStrings()) {
            module.addData(new RiscvAsciz(label(string.getName()),
                    string.getOriginString()));
        }
        for (IrGlobalValue global : irModule.getGlobalValues()) {
            translateGlobal(global);
        }
        for (IrFunction function : irModule.getFunctions()) {
            if (!function.isLibrary()) {
                translateFunction(function);
            }
        }
        return module;
    }

    private void translateGlobal(IrGlobalValue global) {
        String name = label(global.getName());
        IrType type = ((IrPointerType) global.getType()).getReferenceType();
        IrConstant init = global.getValue();

        if (type.isArray()) {
            List<RiscvArray.Segment> segments = new ArrayList<>();
            flatten(init, 0, segments);
            module.addData(new RiscvArray(name, segments, TypeSize.sizeOf(type) / 4));
        } else {
            module.addData(new RiscvWord(name, constBits(init)));
        }
    }

    private int flatten(IrConstant constant, int offset, List<RiscvArray.Segment> out) {
        if (constant instanceof IrArrayValue arrayValue) {
            IrArrayType arrayType = (IrArrayType) arrayValue.getType();
            int elementWords = TypeSize.sizeOf(arrayType.getElementType()) / 4;
            ArrayList<IrConstant> values = arrayValue.getValues();
            int cur = offset;
            for (int i = 0; i < arrayType.getLen(); i++) {
                if (i < values.size()) {
                    cur = flatten(values.get(i), cur, out);
                } else {
                    return cur + (arrayType.getLen() - i) * elementWords;
                }
            }
            return cur;
        }
        int bits = constBits(constant);
        if (bits != 0) {
            out.add(new RiscvArray.Segment(offset, bits));
        }
        return offset + 1;
    }

    private int constBits(IrConstant constant) {
        if (constant instanceof IrIntValue intValue) {
            return intValue.getValue();
        }
        if (constant instanceof IrFloatValue floatValue) {
            return Float.floatToRawIntBits(floatValue.getValue());
        }
        return 0;
    }

    private static List<IrBlock> translationOrder(IrFunction function) {
        List<IrBlock> postorder = new ArrayList<>();
        Set<IrBlock> visited = new HashSet<>();
        Deque<IrBlock> stack = new ArrayDeque<>();
        Deque<Integer> next = new ArrayDeque<>();

        IrBlock entry = function.getBlocks().getFirst();
        stack.push(entry);
        next.push(0);
        visited.add(entry);
        while (!stack.isEmpty()) {
            IrBlock block = stack.peek();
            List<IrBlock> successors = block.getSuccessors();
            int index = next.pop();
            if (index < successors.size()) {
                next.push(index + 1);
                IrBlock successor = successors.get(index);
                if (visited.add(successor)) {
                    stack.push(successor);
                    next.push(0);
                }
            } else {
                postorder.add(stack.pop());
            }
        }

        List<IrBlock> order = new ArrayList<>(function.getBlocks().size());
        for (int i = postorder.size() - 1; i >= 0; i--) {
            order.add(postorder.get(i));
        }
        for (IrBlock block : function.getBlocks()) {
            if (!visited.contains(block)) {
                order.add(block);
            }
        }
        return order;
    }

    private void translateFunction(IrFunction function) {
        curFunction = new RiscvFunction(label(function.getName()));
        module.addFunction(curFunction);

        globalAddress.clear();
        entryPreamble.clear();

        curFunction.getFrame().reserveOutgoingArgs(maxOutgoingStackArgs(function) * 8);

        for (IrBlock block : function.getBlocks()) {
            blockMap.put(block, curFunction.createBlock(block.getName()));
        }

        curEpilogue = curFunction.createBlock(curFunction.getEpilogueLabel());

        prescanAllocas(function);
        prescanPhis(function);

        curBlock = blockMap.get(function.getBlocks().getFirst());
        lowerIncomingArgs(function);

        for (IrBlock block : translationOrder(function)) {
            curBlock = blockMap.get(block);
            for (IrInstruction instr : block.getInstructions()) {
                if (!(instr instanceof PhiInst)) {
                    translateInstr(instr);
                }
            }
        }

        eliminatePhis(function);

        if (!entryPreamble.isEmpty()) {
            blockMap.get(function.getBlocks().getFirst())
                    .getInstructions().addAll(0, entryPreamble);
        }

        curEpilogue.add(new RiscvRet(returnValueReg(function)));

        curFunction.getBlocks().remove(curEpilogue);
        curFunction.getBlocks().add(curEpilogue);
    }

    /** 返回值所在的 ABI 寄存器；void 函数为 null。 */
    private static Reg returnValueReg(IrFunction function) {
        IrType type = function.getType();
        if (type instanceof IrVoidType) {
            return null;
        }
        return type.isFloat() ? PhysReg.of(FloatRegister.FA0) : PhysReg.of(Register.A0);
    }

    private void prescanAllocas(IrFunction function) {
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof AllocaInst alloca) {
                    allocaObjects.put(alloca, curFunction.getFrame().create(
                            FrameObject.Kind.ALLOCA, TypeSize.sizeOf(alloca.getAllocateType())));
                }
            }
        }
    }

    private void prescanPhis(IrFunction function) {
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof PhiInst phi) {
                    valueReg.put(phi, curFunction.newVirtReg(widthOf(phi.getType())));
                } else {
                    break;
                }
            }
        }
    }

    private void lowerIncomingArgs(IrFunction function) {
        int intIdx = 0;
        int floatIdx = 0;
        int stackIdx = 0;
        for (IrArgument arg : function.getArguments()) {
            VirtReg dst = curFunction.newVirtReg(widthOf(arg.getType()));
            valueReg.put(arg, dst);
            boolean isFloat = arg.getType().isFloat();
            boolean inReg = isFloat ? floatIdx < FLOAT_ARG_REGS.length
                                    : intIdx < INT_ARG_REGS.length;
            if (inReg) {
                if (isFloat) {
                    emit(RiscvFloatMv.fmvS(dst, PhysReg.of(FLOAT_ARG_REGS[floatIdx++])));
                } else {
                    emit(new Mv(dst, PhysReg.of(INT_ARG_REGS[intIdx++])));
                }
            } else {
                FrameObject slot = curFunction.getFrame().createIncomingArg(arg, stackIdx++);
                if (isFloat) {
                    emit(new RiscvFloatMem(RiscvFloatMem.MemType.FLW, dst, SP, slot));
                } else {
                    emit(new RiscvMem(loadTypeOf(arg.getType()), dst, SP, slot));
                }
            }
        }
    }

    private int maxOutgoingStackArgs(IrFunction function) {
        int max = 0;
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof CallInst call) {
                    max = Math.max(max, stackArgCount(call));
                }
            }
        }
        return max;
    }

    private int stackArgCount(CallInst call) {
        if (call.getFunction().isVarArg()) {
            return Math.max(0, call.getParas().size() - INT_ARG_REGS.length);
        }
        int intCnt = 0;
        int floatCnt = 0;
        int stackCnt = 0;
        for (IrValue para : call.getParas()) {
            if (para.getType().isFloat()) {
                if (floatCnt < FLOAT_ARG_REGS.length) {
                    floatCnt++;
                } else {
                    stackCnt++;
                }
            } else {
                if (intCnt < INT_ARG_REGS.length) {
                    intCnt++;
                } else {
                    stackCnt++;
                }
            }
        }
        return stackCnt;
    }

    private void translateInstr(IrInstruction instr) {
        if (instr instanceof AllocaInst) {
            // 帧对象已在 prescan 登记，取址在使用点按需物化。
        } else if (instr instanceof StoreInst store) {
            translateStore(store);
        } else if (instr instanceof LoadInst load) {
            translateLoad(load);
        } else if (instr instanceof BinaryOperator binary) {
            translateBinary(binary);
        } else if (instr instanceof CmpInst cmp) {
            translateCmp(cmp);
        } else if (instr instanceof GepInst gep) {
            translateGep(gep);
        } else if (instr instanceof BrInst br) {
            translateBr(br);
        } else if (instr instanceof JumpInst jump) {
            RiscvBlock target = blockMap.get(jump.getTargetBlock());
            curBlock.linkTo(target);
            emit(new RiscvJump(target.getLabel()));
        } else if (instr instanceof RetInst ret) {
            translateRet(ret);
        } else if (instr instanceof CallInst call) {
            translateCall(call);
        } else if (instr instanceof ZextInst zext) {
            VirtReg dst = define(zext);
            emit(new Mv(dst, operand(zext.getValue())));
        } else if (instr instanceof SitofpInst sitofp) {
            VirtReg dst = define(sitofp);
            emit(new RiscvConvert(RiscvConvert.ConvertType.F_FROM_I,
                    dst, operand(sitofp.getValue())));
        } else if (instr instanceof FptosiInst fptosi) {
            Reg src = operand(fptosi.getValue());
            VirtReg dst = define(fptosi);
            emit(new RiscvConvert(RiscvConvert.ConvertType.I_FROM_F, src, dst));
        }
    }

    private void translateStore(StoreInst store) {
        IrValue value = store.getValue();
        Reg val = operand(value);
        Reg addr = address(store.getAddr());
        if (value.getType().isFloat()) {
            emit(new RiscvFloatMem(RiscvFloatMem.MemType.FSW, val, addr, 0));
        } else {
            emit(new RiscvMem(storeTypeOf(value.getType()), val, addr, 0));
        }
    }

    private void translateLoad(LoadInst load) {
        Reg addr = address(load.getPointer());
        VirtReg dst = define(load);
        if (load.getType().isFloat()) {
            emit(new RiscvFloatMem(RiscvFloatMem.MemType.FLW, dst, addr, 0));
        } else {
            emit(new RiscvMem(loadTypeOf(load.getType()), dst, addr, 0));
        }
    }

    private void translateBinary(BinaryOperator binary) {
        if (optimize && selector.selectBinary(binary)) {
            return;
        }
        BinaryOperator.OpType op = binary.getOpType();
        Reg lhs = operand(binary.getLhs());
        Reg rhs = operand(binary.getRhs());
        switch (op) {
            case FADD, FSUB, FMUL, FDIV -> {
                VirtReg dst = define(binary);
                RiscvFloat.FloatType type = switch (op) {
                    case FADD -> RiscvFloat.FloatType.FADD_S;
                    case FSUB -> RiscvFloat.FloatType.FSUB_S;
                    case FMUL -> RiscvFloat.FloatType.FMUL_S;
                    default -> RiscvFloat.FloatType.FDIV_S;
                };
                emit(new RiscvFloat(type, dst, lhs, rhs));
            }
            default -> {
                VirtReg dst = define(binary);
                RiscvBinary.BinaryType type = switch (op) {
                    case ADD -> RiscvBinary.BinaryType.ADDW;
                    case SUB -> RiscvBinary.BinaryType.SUBW;
                    case MUL -> RiscvBinary.BinaryType.MULW;
                    case SDIV -> RiscvBinary.BinaryType.DIVW;
                    case SREM -> RiscvBinary.BinaryType.REMW;
                    // 位运算不需要 `w` 变体：i32 在寄存器里始终是符号扩展的，
                    // 按位与/或的结果自然还是合法的符号扩展 i32。
                    case AND -> RiscvBinary.BinaryType.AND;
                    case OR -> RiscvBinary.BinaryType.OR;
                    default -> RiscvBinary.BinaryType.ADDW;
                };
                emit(new RiscvBinary(type, dst, lhs, rhs));
            }
        }
    }

    private void translateCmp(CmpInst cmp) {
        if (optimize && selector.isFusedIntoBranch(cmp)) {
            return;
        }
        if (cmp.getCmpType() == CmpInst.CmpType.FCMP) {
            translateFloatCmp(cmp);
            return;
        }
        Reg lhs = operand(cmp.getLhs());
        Reg rhs = operand(cmp.getRhs());
        VirtReg dst = define(cmp);
        switch (cmp.getOpType()) {
            case EQ -> {
                emit(new RiscvBinary(RiscvBinary.BinaryType.SUBW, dst, lhs, rhs));
                emit(new RiscvUnary(RiscvUnary.UnaryType.SEQZ, dst, dst));
            }
            case NE -> {
                emit(new RiscvBinary(RiscvBinary.BinaryType.SUBW, dst, lhs, rhs));
                emit(new RiscvUnary(RiscvUnary.UnaryType.SNEZ, dst, dst));
            }
            case SLT -> emit(new RiscvBinary(RiscvBinary.BinaryType.SLT, dst, lhs, rhs));
            case SGT -> emit(new RiscvBinary(RiscvBinary.BinaryType.SLT, dst, rhs, lhs));
            case SLE -> {
                emit(new RiscvBinary(RiscvBinary.BinaryType.SLT, dst, rhs, lhs));
                emit(new RiscvBinary(RiscvBinary.BinaryType.XORI, dst, dst, 1));
            }
            case SGE -> {
                emit(new RiscvBinary(RiscvBinary.BinaryType.SLT, dst, lhs, rhs));
                emit(new RiscvBinary(RiscvBinary.BinaryType.XORI, dst, dst, 1));
            }
            default -> { }
        }
    }

    private void translateFloatCmp(CmpInst cmp) {
        Reg lhs = operand(cmp.getLhs());
        Reg rhs = operand(cmp.getRhs());
        VirtReg dst = define(cmp);
        switch (cmp.getOpType()) {
            case OEQ -> emit(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FEQ_S, dst, lhs, rhs));
            case OLT -> emit(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLT_S, dst, lhs, rhs));
            case OLE -> emit(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLE_S, dst, lhs, rhs));
            case OGT -> emit(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLT_S, dst, rhs, lhs));
            case OGE -> emit(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLE_S, dst, rhs, lhs));
            case ONE -> {
                emit(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FEQ_S, dst, lhs, rhs));
                emit(new RiscvBinary(RiscvBinary.BinaryType.XORI, dst, dst, 1));
            }
            default -> { }
        }
    }

    /**
     * GEP 下降：把逐维偏移拆成**编译期常量部分**与**运行期变量部分**分别累加，
     * 最后一次性合成地址。
     *
     * <p>{@code -O1} 下常量下标完全不发指令，2 的幂元素大小用一条 {@code slli} 取代
     * {@code li + mul}。{@code -O0} 保持每维 {@code li + mul} 的通用路径。
     */
    private void translateGep(GepInst gep) {
        Reg base = address(gep.getPointer());
        IrType curType = ((IrPointerType) gep.getPointer().getType()).getReferenceType();
        ArrayList<IrValue> indices = gep.getIndex();

        long constOffset = 0;
        Reg variable = null;

        for (int i = 0; i < indices.size(); i++) {
            int elemSize;
            IrType nextType;
            boolean firstNoLeadingZero = !gep.hasLeadingZero() && i == 0;
            if (!firstNoLeadingZero && curType instanceof IrArrayType arrayType) {
                elemSize = TypeSize.sizeOf(arrayType.getElementType());
                nextType = arrayType.getElementType();
            } else {
                elemSize = TypeSize.sizeOf(curType);
                nextType = curType;
            }
            curType = nextType;

            Integer constant = optimize ? InstructionSelector.constantOf(indices.get(i)) : null;
            if (constant != null) {
                constOffset += (long) constant * elemSize;
                continue;
            }
            Reg scaled = selector.scaleIndex(operand(indices.get(i)), elemSize, optimize);
            if (variable == null) {
                variable = scaled;
            } else {
                VirtReg sum = curFunction.newPointerVirtReg();
                emit(new RiscvBinary(RiscvBinary.BinaryType.ADD, sum, variable, scaled));
                variable = sum;
            }
        }

        if (constOffset != (int) constOffset) {
            throw new IllegalStateException("gep constant offset out of range: " + constOffset);
        }
        valueReg.put(gep, combineAddress(base, variable, (int) constOffset));
    }


    /** 合成 {@code base + variable + constOffset}；两部分都为空时直接复用 base（零指令）。 */
    private Reg combineAddress(Reg base, Reg variable, int constOffset) {
        Reg address = base;
        if (variable != null) {
            VirtReg sum = curFunction.newPointerVirtReg();
            emit(new RiscvBinary(RiscvBinary.BinaryType.ADD, sum, address, variable));
            address = sum;
        }
        if (constOffset == 0) {
            return address;
        }
        VirtReg result = curFunction.newPointerVirtReg();
        if (Imm.fitsImm12(constOffset)) {
            emit(new RiscvBinary(RiscvBinary.BinaryType.ADDI, result, address, constOffset));
        } else {
            // 常量单独占一个寄存器，不要把 li 与 add 的目标写成同一个——
            // 那样这个寄存器就有两处定义，`LoopConstantHoisting` 会因此拒绝外提
            // （它只搬单定义的 li），活跃区也白白拉长一截。
            VirtReg offset = curFunction.newPointerVirtReg();
            emit(new Li(offset, constOffset));
            emit(new RiscvBinary(RiscvBinary.BinaryType.ADD, result, address, offset));
        }
        return result;
    }

    private void translateBr(BrInst br) {
        RiscvBlock trueBlock = blockMap.get(br.getTrueBlock());
        RiscvBlock falseBlock = blockMap.get(br.getFalseBlock());
        curBlock.linkTo(trueBlock);
        curBlock.linkTo(falseBlock);

        CmpInst fusable = optimize ? selector.fusableCmp(br) : null;
        if (fusable != null) {
            selector.emitCompareBranch(fusable, trueBlock.getLabel());
        } else {
            Reg cond = operand(br.getCond());
            emit(new RiscvBranch(RiscvBranch.BranchType.BNEZ, cond, trueBlock.getLabel()));
        }
        emit(new RiscvJump(falseBlock.getLabel()));
    }
    private void translateRet(RetInst ret) {
        IrValue value = ret.getValue();
        if (value != null) {
            Reg src = operand(value);
            if (value.getType().isFloat()) {
                emit(RiscvFloatMv.fmvS(PhysReg.of(FloatRegister.FA0), src));
            } else {
                emit(new Mv(PhysReg.of(Register.A0), src));
            }
        }
        curBlock.linkTo(curEpilogue);
        emit(new RiscvJump(curFunction.getEpilogueLabel()));
    }

    private void translateCall(CallInst call) {
        IrFunction function = call.getFunction();
        boolean varArg = function.isVarArg();
        ArrayList<IrValue> paras = call.getParas();

        // 先把全部实参算进虚拟寄存器，再统一搬进 ABI 寄存器，
        // 避免"边算边占 a 寄存器"导致后续实参计算踩踏已就位的参数。
        List<Reg> values = new ArrayList<>();
        for (IrValue para : paras) {
            values.add(operand(para));
        }

        RiscvCall callInstr = new RiscvCall(label(function.getName()));
        int intIdx = 0;
        int floatIdx = 0;
        int stackIdx = 0;
        for (int i = 0; i < paras.size(); i++) {
            IrValue para = paras.get(i);
            Reg value = values.get(i);
            boolean isFloat = para.getType().isFloat();

            if (varArg) {
                // 变参 ABI：所有参数走单一整数序列，float 提升为 double 后按位模式传递。
                Reg source = value;
                if (isFloat) {
                    VirtReg promoted = curFunction.newFloatVirtReg();
                    emit(new RiscvFcvtDS(promoted, value));
                    VirtReg bits = curFunction.newPointerVirtReg();
                    emit(RiscvFloatMv.toIntDouble(bits, promoted));
                    source = bits;
                }
                if (intIdx < INT_ARG_REGS.length) {
                    Register dst = INT_ARG_REGS[intIdx++];
                    emit(new Mv(PhysReg.of(dst), source));
                    callInstr.addArgReg(dst);
                } else {
                    RiscvMem.MemType type = isFloat
                            ? RiscvMem.MemType.SD : storeTypeOf(para.getType());
                    emit(new RiscvMem(type, source, SP, stackIdx++ * 8));
                }
                continue;
            }

            if (isFloat) {
                if (floatIdx < FLOAT_ARG_REGS.length) {
                    FloatRegister dst = FLOAT_ARG_REGS[floatIdx++];
                    emit(RiscvFloatMv.fmvS(PhysReg.of(dst), value));
                    callInstr.addArgReg(dst);
                } else {
                    emit(new RiscvFloatMem(RiscvFloatMem.MemType.FSW, value, SP, stackIdx++ * 8));
                }
            } else {
                if (intIdx < INT_ARG_REGS.length) {
                    Register dst = INT_ARG_REGS[intIdx++];
                    emit(new Mv(PhysReg.of(dst), value));
                    callInstr.addArgReg(dst);
                } else {
                    emit(new RiscvMem(storeTypeOf(para.getType()), value, SP, stackIdx++ * 8));
                }
            }
        }

        emit(callInstr);

        if (!(call.getType() instanceof IrVoidType)) {
            VirtReg dst = define(call);
            if (call.getType().isFloat()) {
                emit(RiscvFloatMv.fmvS(dst, PhysReg.of(FloatRegister.FA0)));
            } else {
                emit(new Mv(dst, PhysReg.of(Register.A0)));
            }
        }
    }

    // ================= Phi 消除 =================

    /**
     * 在前驱边上插并行复制来消除 Phi。临界边先拆分；同一条边上的多个 Phi 用
     * 并行复制串行化处理，成环时新建一个虚拟寄存器破环（无需落栈）。
     */
    private void eliminatePhis(IrFunction function) {
        for (IrBlock irBlock : function.getBlocks()) {
            List<PhiInst> phis = phisOf(irBlock);
            if (phis.isEmpty()) {
                continue;
            }
            RiscvBlock target = blockMap.get(irBlock);
            List<IrBlock> predecessors = irBlock.getPredecessors();
            for (IrBlock irPred : predecessors) {
                RiscvBlock pred = blockMap.get(irPred);
                boolean critical = irPred.getSuccessors().size() > 1 && predecessors.size() > 1;
                RiscvBlock insertInto = critical ? splitEdge(pred, target) : pred;
                emitPhiCopies(insertInto, phis, irPred, critical);
            }
        }
    }

    private List<PhiInst> phisOf(IrBlock block) {
        List<PhiInst> phis = new ArrayList<>();
        for (IrInstruction instr : block.getInstructions()) {
            if (instr instanceof PhiInst phi) {
                phis.add(phi);
            } else {
                break; // Phi 恒在块首
            }
        }
        return phis;
    }

    /** 拆临界边：新建一个只做复制并跳向原目标的块，并把前驱的跳转改指向它。 */
    private RiscvBlock splitEdge(RiscvBlock pred, RiscvBlock target) {
        RiscvBlock split = new RiscvBlock(
                curFunction.getName() + "_split" + splitCounter++, curFunction);
        curFunction.addBlock(split);
        retarget(pred, target.getLabel(), split.getLabel());
        split.add(new RiscvJump(target.getLabel()));
        pred.getSuccessors().remove(target);
        target.getPredecessors().remove(pred);
        pred.linkTo(split);
        split.linkTo(target);
        return split;
    }

    private void retarget(RiscvBlock pred, String from, String to) {
        for (RiscvText instr : pred.getInstructions()) {
            if (instr instanceof RiscvBranch branch && branch.getLabel().equals(from)) {
                branch.setLabel(to);
            } else if (instr instanceof RiscvCompareBranch branch
                    && branch.getLabel().equals(from)) {
                branch.setLabel(to);
            } else if (instr instanceof RiscvJump jump && jump.getLabel().equals(from)) {
                jump.setLabel(to);
            }
        }
    }

    private void emitPhiCopies(RiscvBlock into, List<PhiInst> phis,
                               IrBlock irPred, boolean atBlockHead) {
        RiscvBlock saved = curBlock;
        RiscvBlock scratch = new RiscvBlock("scratch", curFunction);
        curBlock = scratch;

        List<Reg> destinations = new ArrayList<>();
        List<Reg> sources = new ArrayList<>();
        for (PhiInst phi : phis) {
            IrValue incoming = phi.getIncomingValueFor(irPred);
            if (incoming == null) {
                // 中端任何删块/折分支的 pass 都必须同步维护 incoming。
                throw new IllegalStateException("phi " + phi.getName()
                        + " has no incoming for predecessor " + irPred.getName());
            }
            destinations.add(regOf(phi));
            sources.add(operand(incoming));
        }
        sequentializeParallelCopy(destinations, sources);

        curBlock = saved;
        if (atBlockHead) {
            into.getInstructions().addAll(0, scratch.getInstructions());
        } else {
            int index = into.getInstructions().size();
            while (index > 0 && into.getInstructions().get(index - 1).isTerminator()) {
                index--;
            }
            into.getInstructions().addAll(index, scratch.getInstructions());
        }
    }

    /**
     * 并行复制串行化：反复发射「目标不被任何待发射复制读取」的复制；
     * 剩余部分必成环，新建一个虚拟寄存器保存环上某个目标的旧值来打断。
     */
    private void sequentializeParallelCopy(List<Reg> destinations, List<Reg> sources) {
        List<Reg> dsts = new ArrayList<>(destinations);
        List<Reg> srcs = new ArrayList<>(sources);
        for (int i = dsts.size() - 1; i >= 0; i--) {
            if (dsts.get(i) == srcs.get(i)) {
                dsts.remove(i);
                srcs.remove(i);
            }
        }

        while (!dsts.isEmpty()) {
            int ready = -1;
            for (int i = 0; i < dsts.size(); i++) {
                if (!srcs.contains(dsts.get(i))) {
                    ready = i;
                    break;
                }
            }
            if (ready >= 0) {
                emitCopy(dsts.get(ready), srcs.get(ready));
                dsts.remove(ready);
                srcs.remove(ready);
                continue;
            }
            // 全部互相引用 → 成环：把环上第一个目标的旧值搬到新虚拟寄存器。
            Reg cyclic = dsts.getFirst();
            VirtReg temp = curFunction.newVirtReg(widthOf(cyclic));
            emitCopy(temp, cyclic);
            for (int i = 0; i < srcs.size(); i++) {
                if (srcs.get(i) == cyclic) {
                    srcs.set(i, temp);
                }
            }
        }
    }

    private void emitCopy(Reg dst, Reg src) {
        if (dst.isFloat()) {
            emit(RiscvFloatMv.fmvS(dst, src));
        } else {
            emit(new Mv(dst, src));
        }
    }

    /**
     * 全局/字符串的符号地址。{@code -O1} 下同一函数内只发一条 {@code la}，
     * 统一插在 entry 块（entry 支配一切，且天然提出了所有循环）。
     * <b>只缓存地址，绝不缓存 load 出来的值</b>——全局的值随时可能被 store 改写。
     */
    private Reg globalAddressOf(IrValue global, String name) {
        if (!optimize) {
            VirtReg addr = curFunction.newPointerVirtReg();
            emit(new La(addr, label(name)));
            return addr;
        }
        return globalAddress.computeIfAbsent(global, key -> {
            VirtReg addr = curFunction.newPointerVirtReg();
            entryPreamble.add(new La(addr, label(name)));
            return addr;
        });
    }

    // ================= 值 / 地址 物化 =================

    /** 为一条有结果的指令新建目标虚拟寄存器并登记。 */
    VirtReg define(IrInstruction instr) {
        VirtReg reg = curFunction.newVirtReg(widthOf(instr.getType()));
        valueReg.put(instr, reg);
        return reg;
    }

    private Reg regOf(IrValue value) {
        Reg reg = valueReg.get(value);
        if (reg == null) {
            throw new IllegalStateException("value has no register: " + value.getName());
        }
        return reg;
    }

    /** 取值：常量当场物化，全局取地址后装载，其余读已登记的虚拟寄存器。 */
    Reg operand(IrValue value) {
        if (value instanceof IrIntValue intValue) {
            return intConstant(intValue.getValue());
        }
        if (value instanceof IrBoolValue boolValue) {
            return intConstant(boolValue.getValue());
        }
        if (value instanceof IrFloatValue floatValue) {
            VirtReg bits = curFunction.newIntVirtReg();
            emit(new Li(bits, Float.floatToRawIntBits(floatValue.getValue())));
            VirtReg dst = curFunction.newFloatVirtReg();
            emit(RiscvFloatMv.fromInt(dst, bits));
            return dst;
        }
        if (value instanceof IrGlobalValue global) {
            Reg addr = globalAddressOf(global, global.getName());
            IrType type = ((IrPointerType) global.getType()).getReferenceType();
            if (type.isFloat()) {
                VirtReg dst = curFunction.newFloatVirtReg();
                emit(new RiscvFloatMem(RiscvFloatMem.MemType.FLW, dst, addr, 0));
                return dst;
            }
            VirtReg dst = curFunction.newVirtReg(widthOf(type));
            emit(new RiscvMem(loadTypeOf(type), dst, addr, 0));
            return dst;
        }
        return regOf(value);
    }

    /** 常量 0 直接用 zero 寄存器，省一条 li。 */
    private Reg intConstant(int value) {
        if (value == 0) {
            return ZERO;
        }
        VirtReg reg = curFunction.newIntVirtReg();
        emit(new Li(reg, value));
        return reg;
    }

    /** 取地址：全局取符号地址，alloca 取帧对象地址，其余（gep 结果、指针形参）本身就是地址值。 */
    private Reg address(IrValue value) {
        if (value instanceof IrGlobalValue global) {
            return globalAddressOf(global, global.getName());
        }
        if (value instanceof IrGlobalString string) {
            return globalAddressOf(string, string.getName());
        }
        if (value instanceof AllocaInst alloca) {
            VirtReg addr = curFunction.newPointerVirtReg();
            emit(new FrameAddr(addr, allocaObjects.get(alloca)));
            return addr;
        }
        return regOf(value);
    }

    // ================= 杂项 =================

    void emit(RiscvText instruction) {
        curBlock.add(instruction);
    }

    /** 把一个 IR 值直接绑定到已有寄存器（指令选择的「零指令」结果用）。 */
    void bind(IrValue value, Reg register) {
        valueReg.put(value, register);
    }

    /** 当前正在翻译的函数（虚拟寄存器供应）。 */
    RiscvFunction function() {
        return curFunction;
    }

    /** IR 名（`@f0`）→ 汇编标签（`f0`）。 */
    private static String label(String irName) {
        return irName.startsWith("@") ? irName.substring(1) : irName;
    }

    private static VirtReg.Width widthOf(IrType type) {
        if (type.isFloat()) {
            return VirtReg.Width.F;
        }
        return type.isPointer() ? VirtReg.Width.D : VirtReg.Width.W;
    }

    private static VirtReg.Width widthOf(Reg reg) {
        if (reg instanceof VirtReg virtReg) {
            return virtReg.width();
        }
        return reg.isFloat() ? VirtReg.Width.F : VirtReg.Width.D;
    }

    private static RiscvMem.MemType loadTypeOf(IrType type) {
        return type.isPointer() ? RiscvMem.MemType.LD : RiscvMem.MemType.LW;
    }

    private static RiscvMem.MemType storeTypeOf(IrType type) {
        return type.isPointer() ? RiscvMem.MemType.SD : RiscvMem.MemType.SW;
    }
}