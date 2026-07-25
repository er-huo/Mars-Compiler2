package backend;

import backend.riscv.FloatRegister;
import backend.riscv.Register;
import backend.riscv.data.RiscvArray;
import backend.riscv.data.RiscvAsciz;
import backend.riscv.data.RiscvWord;
import backend.riscv.text.RiscvBinary;
import backend.riscv.text.RiscvBranch;
import backend.riscv.text.RiscvCall;
import backend.riscv.text.RiscvConvert;
import backend.riscv.text.RiscvFcvtDS;
import backend.riscv.text.RiscvFloat;
import backend.riscv.text.RiscvFloatCmp;
import backend.riscv.text.RiscvFloatMem;
import backend.riscv.text.RiscvFloatMv;
import backend.riscv.text.RiscvJump;
import backend.riscv.text.RiscvLabel;
import backend.riscv.text.RiscvMem;
import backend.riscv.text.RiscvRet;
import backend.riscv.text.RiscvUnary;
import backend.riscv.text.fake.Li;
import midend.llvm.IrValue;
import midend.llvm.constant.IrConstant;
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
import midend.llvm.type.derived.IrArrayType;
import midend.llvm.type.derived.IrPointerType;
import midend.llvm.type.basic.IrVoidType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class Translator {
    private static Translator INSTANCE = new Translator();
    private int frameSize;
    private String epilogueLabel;
    // 每个 Phi 的影子槽偏移：两阶段消解用（阶段1 incoming→影子，阶段2 影子→正式槽）。
    private final HashMap<PhiInst, Integer> phiShadowOffset = new HashMap<>();
    private int splitBlockCounter;
    private final List<Runnable> pendingSplitBlocks = new ArrayList<>();

    // 临时寄存器约定：整数用 t0/t1/t2，浮点用 ft0/ft1。
    private static final Register T0 = Register.T0;
    private static final Register T1 = Register.T1;
    private static final Register T2 = Register.T2;
    private static final FloatRegister FT0 = FloatRegister.FT0;
    private static final FloatRegister FT1 = FloatRegister.FT1;

    private Translator() {}

    public static Translator getInstance() {
        return INSTANCE;
    }

    public void translate(IrModule module) {
        for (IrGlobalString str : module.getGlobalStrings()) {
            RiscvBuilder.addData(new RiscvAsciz(RiscvBuilder.label(str.getName()), str.getOriginString()));
        }

        for (IrGlobalValue global : module.getGlobalValues()) {
            translateGlobal(global);
        }

        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary()) {
                continue;
            }
            translateFunction(function);
        }
    }

    private void translateGlobal(IrGlobalValue global) {
        String name = RiscvBuilder.label(global.getName());
        IrType type = ((IrPointerType) global.getType()).getReferenceType();
        IrConstant init = global.getValue();

        if (type.isArray()) {
            List<RiscvArray.Segment> segments = new ArrayList<>();
            flatten(init, 0, segments);
            int totalWords = TypeSize.sizeOf(type) / 4;
            RiscvBuilder.addData(new RiscvArray(name, segments, totalWords));
        } else {
            RiscvBuilder.addData(new RiscvWord(name, constBits(init)));
        }
    }

    private int flatten(IrConstant constant, int offset, List<RiscvArray.Segment> out) {
        if (constant instanceof IrArrayValue arrayValue) {
            IrArrayType arrayType = (IrArrayType) arrayValue.getType();
            IrType elementType = arrayType.getElementType();
            int elementWords = TypeSize.sizeOf(elementType) / 4;
            ArrayList<IrConstant> values = arrayValue.getValues();
            int cur = offset;
            for (int i = 0; i < arrayType.getLen(); i++) {
                if (i < values.size()) {
                    cur = flatten(values.get(i), cur, out);
                } else {
                    int remainingWords = (arrayType.getLen() - i) * elementWords;
                    return cur + remainingWords;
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

    private void translateFunction(IrFunction function) {
        StackFrame frame = new StackFrame();
        RiscvBuilder.setCurFrame(frame);
        epilogueLabel = RiscvBuilder.label(function.getName()) + "_epilogue";
        phiShadowOffset.clear();
        splitBlockCounter = 0;
        pendingSplitBlocks.clear();

        for (int i = 0; i < maxOutgoingStackArgs(function); i++) {
            frame.allocateAnonymous(8);
        }

        prescan(function, frame);
        int raOffset = frame.allocateAnonymous(8);
        frameSize = frame.getAlignedSize();

        RiscvBuilder.addText(new RiscvLabel(RiscvBuilder.label(function.getName())));
        // 下移 sp，保存 ra
        emitAddSp(-frameSize);
        RiscvBuilder.mem(RiscvMem.MemType.SD, Register.RA, Register.SP, raOffset);

        storeIncomingArgs(function);
        for (IrBlock block : function.getBlocks()) {
            RiscvBuilder.addText(new RiscvLabel(block.getName()));
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof PhiInst) {
                    // Phi 本身不发码，值由前驱边的消解写入其栈槽。
                    continue;
                }
                translateInstr(instr);
            }
        }

        RiscvBuilder.addText(new RiscvLabel(epilogueLabel));
        RiscvBuilder.mem(RiscvMem.MemType.LD, Register.RA, Register.SP, raOffset);
        emitAddSp(frameSize);
        RiscvBuilder.addText(new RiscvRet());

        // 拆出的临界边 split 块统一置于 epilogue 之后（RISC-V 无 fall-through 依赖）。
        for (Runnable emit : pendingSplitBlocks) {
            emit.run();
        }
    }

    private void prescan(IrFunction function, StackFrame frame) {
        for (IrArgument arg : function.getArguments()) {
            frame.allocate(arg, TypeSize.sizeOf(arg.getType()));
        }
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof AllocaInst alloca) {
                    frame.allocate(alloca, TypeSize.sizeOf(alloca.getAllocateType()));
                } else if (!instr.getType().isVoid()) {
                    frame.allocate(instr, TypeSize.sizeOf(instr.getType()));
                    if (instr instanceof PhiInst phi) {
                        // 额外分配影子槽，供两阶段并行复制消解使用。
                        phiShadowOffset.put(phi, frame.allocateAnonymous(TypeSize.sizeOf(phi.getType())));
                    }
                }
            }
        }
    }

    private void storeIncomingArgs(IrFunction function) {
        int intIdx = 0;
        int floatIdx = 0;
        int stackIdx = 0;
        for (IrArgument arg : function.getArguments()) {
            boolean isFloat = arg.getType().isFloat();
            boolean inReg = isFloat ? floatIdx < FLOAT_ARG_REGS.length
                                    : intIdx < INT_ARG_REGS.length;
            if (inReg) {
                if (isFloat) {
                    RiscvBuilder.storeFloatToSlot(arg, FLOAT_ARG_REGS[floatIdx++]);
                } else {
                    RiscvBuilder.storeRegisterToSlot(arg, INT_ARG_REGS[intIdx++]);
                }
            } else {
                int srcOffset = frameSize + stackIdx * 8;
                stackIdx++;
                if (isFloat) {
                    RiscvBuilder.floatMem(RiscvFloatMem.MemType.FLW, FT0, Register.SP, srcOffset);
                    RiscvBuilder.storeFloatToSlot(arg, FT0);
                } else {
                    RiscvMem.MemType lt = arg.getType().isPointer()
                            ? RiscvMem.MemType.LD : RiscvMem.MemType.LW;
                    RiscvBuilder.mem(lt, T0, Register.SP, srcOffset);
                    RiscvBuilder.storeRegisterToSlot(arg, T0);
                }
            }
        }
    }

    private int maxOutgoingStackArgs(IrFunction function) {
        int max = 0;
        for (IrBlock block : function.getBlocks()) {
            for (IrInstruction instr : block.getInstructions()) {
                if (instr instanceof CallInst call) {
                    int stackCnt;
                    if (call.getFunction().isVarArg()) {
                        // 变参：所有参数走单一整数序列，超过 8 个溢出。
                        stackCnt = Math.max(0, call.getParas().size() - INT_ARG_REGS.length);
                    } else {
                        int intCnt = 0;
                        int floatCnt = 0;
                        stackCnt = 0;
                        for (IrValue para : call.getParas()) {
                            if (para.getType().isFloat()) {
                                if (floatCnt < FLOAT_ARG_REGS.length) floatCnt++;
                                else stackCnt++;
                            } else {
                                if (intCnt < INT_ARG_REGS.length) intCnt++;
                                else stackCnt++;
                            }
                        }
                    }
                    max = Math.max(max, stackCnt);
                }
            }
        }
        return max;
    }

    private void translateInstr(IrInstruction instr) {
        if (instr instanceof AllocaInst) {
            // do nothing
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
            // 唯一后继，非临界边：消解目标块 Phi 后直接跳转。
            IrBlock target = jump.getTargetBlock();
            emitPhiCopies(jump.getBlock(), target);
            RiscvBuilder.addText(new RiscvJump(target.getName()));
        } else if (instr instanceof RetInst ret) {
            translateRet(ret);
        } else if (instr instanceof CallInst call) {
            translateCall(call);
        } else if (instr instanceof ZextInst zext) {
            translateZext(zext);
        } else if (instr instanceof SitofpInst sitofp) {
            translateSitofp(sitofp);
        } else if (instr instanceof FptosiInst fptosi) {
            translateFptosi(fptosi);
        }
    }

    private void translateStore(StoreInst store) {
        IrValue value = store.getValue();
        IrValue addr = store.getAddr();
        if (value.getType().isFloat()) {
            RiscvBuilder.loadFloatToRegister(value, FT0, T2);
            RiscvBuilder.loadAddressToRegister(addr, T0);
            RiscvBuilder.addText(new backend.riscv.text.RiscvFloatMem(
                    backend.riscv.text.RiscvFloatMem.MemType.FSW, FT0, T0, 0));
        } else {
            RiscvBuilder.loadValueToRegister(value, T1);
            RiscvBuilder.loadAddressToRegister(addr, T0);
            RiscvMem.MemType memType = value.getType().isPointer()
                    ? RiscvMem.MemType.SD : RiscvMem.MemType.SW;
            RiscvBuilder.addText(new RiscvMem(memType, T1, T0, 0));
        }
    }

    private void translateLoad(LoadInst load) {
        IrValue pointer = load.getPointer();
        if (load.getType().isFloat()) {
            RiscvBuilder.loadAddressToRegister(pointer, T0);
            RiscvBuilder.addText(new backend.riscv.text.RiscvFloatMem(
                    backend.riscv.text.RiscvFloatMem.MemType.FLW, FT0, T0, 0));
            RiscvBuilder.storeFloatToSlot(load, FT0);
        } else {
            RiscvBuilder.loadAddressToRegister(pointer, T0);
            RiscvMem.MemType memType = load.getType().isPointer()
                    ? RiscvMem.MemType.LD : RiscvMem.MemType.LW;
            RiscvBuilder.addText(new RiscvMem(memType, T0, T0, 0));
            RiscvBuilder.storeRegisterToSlot(load, T0);
        }
    }

    private void translateBinary(BinaryOperator binary) {
        BinaryOperator.OpType op = binary.getOpType();
        switch (op) {
            case FADD, FSUB, FMUL, FDIV -> {
                RiscvBuilder.loadFloatToRegister(binary.getLhs(), FT0, T2);
                RiscvBuilder.loadFloatToRegister(binary.getRhs(), FT1, T2);
                RiscvFloat.FloatType ft = switch (op) {
                    case FADD -> RiscvFloat.FloatType.FADD_S;
                    case FSUB -> RiscvFloat.FloatType.FSUB_S;
                    case FMUL -> RiscvFloat.FloatType.FMUL_S;
                    default -> RiscvFloat.FloatType.FDIV_S;
                };
                RiscvBuilder.addText(new RiscvFloat(ft, FT0, FT0, FT1));
                RiscvBuilder.storeFloatToSlot(binary, FT0);
            }
            default -> {
                RiscvBuilder.loadValueToRegister(binary.getLhs(), T0);
                RiscvBuilder.loadValueToRegister(binary.getRhs(), T1);
                RiscvBinary.BinaryType bt = switch (op) {
                    case ADD -> RiscvBinary.BinaryType.ADDW;
                    case SUB -> RiscvBinary.BinaryType.SUBW;
                    case MUL -> RiscvBinary.BinaryType.MULW;
                    case SDIV -> RiscvBinary.BinaryType.DIVW;
                    case SREM -> RiscvBinary.BinaryType.REMW;
                    default -> RiscvBinary.BinaryType.ADDW;
                };
                RiscvBuilder.addText(new RiscvBinary(bt, T0, T0, T1));
                RiscvBuilder.storeRegisterToSlot(binary, T0);
            }
        }
    }

    private void translateCmp(CmpInst cmp) {
        if (cmp.getCmpType() == CmpInst.CmpType.FCMP) {
            translateFloatCmp(cmp);
            return;
        }
        RiscvBuilder.loadValueToRegister(cmp.getLhs(), T0);
        RiscvBuilder.loadValueToRegister(cmp.getRhs(), T1);
        switch (cmp.getOpType()) {
            case EQ -> {
                RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.SUBW, T0, T0, T1));
                RiscvBuilder.addText(new RiscvUnary(RiscvUnary.UnaryType.SEQZ, T0, T0));
            }
            case NE -> {
                RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.SUBW, T0, T0, T1));
                RiscvBuilder.addText(new RiscvUnary(RiscvUnary.UnaryType.SNEZ, T0, T0));
            }
            case SLT -> RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.SLT, T0, T0, T1));
            case SGT -> RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.SLT, T0, T1, T0));
            case SLE -> {
                RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.SLT, T0, T1, T0));
                RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.XORI, T0, T0, 1));
            }
            case SGE -> {
                RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.SLT, T0, T0, T1));
                RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.XORI, T0, T0, 1));
            }
            default -> { }
        }
        RiscvBuilder.storeRegisterToSlot(cmp, T0);
    }

    private void translateFloatCmp(CmpInst cmp) {
        RiscvBuilder.loadFloatToRegister(cmp.getLhs(), FT0, T2);
        RiscvBuilder.loadFloatToRegister(cmp.getRhs(), FT1, T2);
        switch (cmp.getOpType()) {
            case OEQ -> RiscvBuilder.addText(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FEQ_S, T0, FT0, FT1));
            case OLT -> RiscvBuilder.addText(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLT_S, T0, FT0, FT1));
            case OLE -> RiscvBuilder.addText(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLE_S, T0, FT0, FT1));
            case OGT -> RiscvBuilder.addText(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLT_S, T0, FT1, FT0));
            case OGE -> RiscvBuilder.addText(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FLE_S, T0, FT1, FT0));
            case ONE -> {
                RiscvBuilder.addText(new RiscvFloatCmp(RiscvFloatCmp.CmpType.FEQ_S, T0, FT0, FT1));
                RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.XORI, T0, T0, 1));
            }
            default -> { }
        }
        RiscvBuilder.storeRegisterToSlot(cmp, T0);
    }

    private void translateGep(GepInst gep) {
        RiscvBuilder.loadAddressToRegister(gep.getPointer(), T0);

        IrType curType = ((IrPointerType) gep.getPointer().getType()).getReferenceType();
        ArrayList<IrValue> indices = gep.getIndex();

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

            IrValue index = indices.get(i);
            RiscvBuilder.loadValueToRegister(index, T1);
            RiscvBuilder.addText(new Li(T2, elemSize));
            RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.MUL, T1, T1, T2));
            RiscvBuilder.addText(new RiscvBinary(RiscvBinary.BinaryType.ADD, T0, T0, T1));
            curType = nextType;
        }
        RiscvBuilder.storeRegisterToSlot(gep, T0);
    }

    private void translateBr(BrInst br) {
        IrBlock fromBlock = br.getBlock();
        RiscvBuilder.loadValueToRegister(br.getCond(), T0);
        String trueTarget = edgeTarget(fromBlock, br.getTrueBlock());
        String falseTarget = edgeTarget(fromBlock, br.getFalseBlock());
        RiscvBuilder.addText(new RiscvBranch(RiscvBranch.BranchType.BNEZ, T0, trueTarget));
        RiscvBuilder.addText(new RiscvJump(falseTarget));
    }

    /**
     * 返回条件跳转某条边的实际目标标签：目标块无 Phi → 直接跳原块；
     * 有 Phi → 拆临界边，生成一个 split 块（消解 + 跳原块），返回 split 标签。
     */
    private String edgeTarget(IrBlock fromBlock, IrBlock target) {
        if (!hasPhi(target)) {
            return target.getName();
        }
        String splitLabel = epilogueLabel.replace("_epilogue", "") + "_split" + (splitBlockCounter++);
        pendingSplitBlocks.add(() -> {
            RiscvBuilder.addText(new RiscvLabel(splitLabel));
            emitPhiCopies(fromBlock, target);
            RiscvBuilder.addText(new RiscvJump(target.getName()));
        });
        return splitLabel;
    }

    private boolean hasPhi(IrBlock block) {
        return block.getFirst() instanceof PhiInst;
    }

    /**
     * 两阶段并行复制消解：把从 fromBlock 进入 target 的所有 Phi 的 incoming 值落地到
     * 各 Phi 的正式栈槽。阶段1 把 incoming 读出写入各 Phi 影子槽（读的都是旧值），
     * 阶段2 再从影子槽拷进正式槽——避免同边 Phi 互相引用时的 lost-copy。
     */
    private void emitPhiCopies(IrBlock fromBlock, IrBlock target) {
        ArrayList<PhiInst> phis = new ArrayList<>();
        for (IrInstruction instr : target.getInstructions()) {
            if (instr instanceof PhiInst phi) {
                phis.add(phi);
            } else {
                break; // Phi 都在块首，遇到非 Phi 即止
            }
        }
        if (phis.isEmpty()) {
            return;
        }
        // 阶段1：incoming → 影子槽
        for (PhiInst phi : phis) {
            IrValue incoming = phi.getIncomingValueFor(fromBlock);
            int shadow = phiShadowOffset.get(phi);
            if (phi.getType().isFloat()) {
                RiscvBuilder.loadFloatToRegister(incoming, FT0, T2);
                RiscvBuilder.floatMem(RiscvFloatMem.MemType.FSW, FT0, Register.SP, shadow);
            } else {
                RiscvBuilder.loadValueToRegister(incoming, T0);
                RiscvBuilder.mem(RiscvMem.MemType.SW, T0, Register.SP, shadow);
            }
        }
        // 阶段2：影子槽 → 正式槽
        for (PhiInst phi : phis) {
            int shadow = phiShadowOffset.get(phi);
            if (phi.getType().isFloat()) {
                RiscvBuilder.floatMem(RiscvFloatMem.MemType.FLW, FT0, Register.SP, shadow);
                RiscvBuilder.storeFloatToSlot(phi, FT0);
            } else {
                RiscvBuilder.mem(RiscvMem.MemType.LW, T0, Register.SP, shadow);
                RiscvBuilder.storeRegisterToSlot(phi, T0);
            }
        }
    }

    private void translateRet(RetInst ret) {
        IrValue value = ret.getValue();
        if (value != null) {
            if (value.getType().isFloat()) {
                RiscvBuilder.loadFloatToRegister(value, FloatRegister.FA0, T2);
            } else {
                RiscvBuilder.loadValueToRegister(value, Register.A0);
            }
        }
        RiscvBuilder.addText(new RiscvJump(epilogueLabel));
    }

    private void translateCall(CallInst call) {
        IrFunction function = call.getFunction();
        if (function.isVarArg()) {
            translateVarArgCall(call);
            return;
        }
        ArrayList<IrValue> paras = call.getParas();

        int intIdx = 0;
        int floatIdx = 0;
        int stackIdx = 0;
        for (IrValue para : paras) {
            boolean isFloat = para.getType().isFloat();
            boolean inReg = isFloat ? floatIdx < FLOAT_ARG_REGS.length
                                    : intIdx < INT_ARG_REGS.length;
            if (inReg) {
                if (isFloat) {
                    RiscvBuilder.loadFloatToRegister(para, FLOAT_ARG_REGS[floatIdx++], T2);
                } else {
                    RiscvBuilder.loadValueToRegister(para, INT_ARG_REGS[intIdx++]);
                }
            } else {
                int dstOffset = stackIdx * 8;
                stackIdx++;
                if (isFloat) {
                    RiscvBuilder.loadFloatToRegister(para, FT0, T2);
                    RiscvBuilder.floatMem(RiscvFloatMem.MemType.FSW, FT0, Register.SP, dstOffset);
                } else {
                    RiscvBuilder.loadValueToRegister(para, T0);
                    RiscvMem.MemType st = para.getType().isPointer()
                            ? RiscvMem.MemType.SD : RiscvMem.MemType.SW;
                    RiscvBuilder.mem(st, T0, Register.SP, dstOffset);
                }
            }
        }

        RiscvBuilder.addText(new RiscvCall(RiscvBuilder.label(function.getName())));

        if (!(call.getType() instanceof IrVoidType)) {
            if (call.getType().isFloat()) {
                RiscvBuilder.storeFloatToSlot(call, FloatRegister.FA0);
            } else {
                RiscvBuilder.storeRegisterToSlot(call, Register.A0);
            }
        }
    }

    // 变参函数调用（如 putf）。RISC-V 变参 ABI：所有参数走单一整数寄存器序列 a0-a7，
    // 溢出到栈（每个 8 字节）；浮点参数按 C 默认实参提升为 double，再以 64 位位模式
    private void translateVarArgCall(CallInst call) {
        IrFunction function = call.getFunction();
        ArrayList<IrValue> paras = call.getParas();

        int intIdx = 0;
        int stackIdx = 0;
        for (IrValue para : paras) {
            boolean isFloat = para.getType().isFloat();
            if (intIdx < INT_ARG_REGS.length) {
                Register dst = INT_ARG_REGS[intIdx++];
                if (isFloat) {
                    // float → double → 整数寄存器
                    RiscvBuilder.loadFloatToRegister(para, FT0, T2);
                    RiscvBuilder.addText(new RiscvFcvtDS(FT0, FT0));
                    RiscvBuilder.addText(RiscvFloatMv.toIntDouble(dst, FT0));
                } else {
                    RiscvBuilder.loadValueToRegister(para, dst);
                }
            } else {
                // 溢出到栈，每个 8 字节。
                int dstOffset = stackIdx * 8;
                stackIdx++;
                if (isFloat) {
                    RiscvBuilder.loadFloatToRegister(para, FT0, T2);
                    RiscvBuilder.addText(new RiscvFcvtDS(FT0, FT0));
                    RiscvBuilder.addText(RiscvFloatMv.toIntDouble(T0, FT0));
                    RiscvBuilder.mem(RiscvMem.MemType.SD, T0, Register.SP, dstOffset);
                } else {
                    RiscvBuilder.loadValueToRegister(para, T0);
                    RiscvMem.MemType st = para.getType().isPointer()
                            ? RiscvMem.MemType.SD : RiscvMem.MemType.SW;
                    RiscvBuilder.mem(st, T0, Register.SP, dstOffset);
                }
            }
        }

        RiscvBuilder.addText(new RiscvCall(RiscvBuilder.label(function.getName())));

        if (!(call.getType() instanceof IrVoidType)) {
            if (call.getType().isFloat()) {
                RiscvBuilder.storeFloatToSlot(call, FloatRegister.FA0);
            } else {
                RiscvBuilder.storeRegisterToSlot(call, Register.A0);
            }
        }
    }

    private void translateZext(ZextInst zext) {
        RiscvBuilder.loadValueToRegister(zext.getValue(), T0);
        RiscvBuilder.storeRegisterToSlot(zext, T0);
    }

    private void translateSitofp(SitofpInst sitofp) {
        RiscvBuilder.loadValueToRegister(sitofp.getValue(), T0);
        RiscvBuilder.addText(new RiscvConvert(RiscvConvert.ConvertType.F_FROM_I, FT0, T0));
        RiscvBuilder.storeFloatToSlot(sitofp, FT0);
    }

    private void translateFptosi(FptosiInst fptosi) {
        RiscvBuilder.loadFloatToRegister(fptosi.getValue(), FT0, T2);
        RiscvBuilder.addText(new RiscvConvert(RiscvConvert.ConvertType.I_FROM_F, FT0, T0));
        RiscvBuilder.storeRegisterToSlot(fptosi, T0);
    }

    private void emitAddSp(int delta) {
        if (delta != 0) {
            RiscvBuilder.addi(Register.SP, Register.SP, delta);
        }
    }

    private static final Register[] INT_ARG_REGS = {
            Register.A0, Register.A1, Register.A2, Register.A3,
            Register.A4, Register.A5, Register.A6, Register.A7
    };
    private static final FloatRegister[] FLOAT_ARG_REGS = {
            FloatRegister.FA0, FloatRegister.FA1, FloatRegister.FA2, FloatRegister.FA3,
            FloatRegister.FA4, FloatRegister.FA5, FloatRegister.FA6, FloatRegister.FA7
    };
}