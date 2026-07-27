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
import backend.riscv.text.RiscvBinary;
import backend.riscv.text.RiscvFloatMem;
import backend.riscv.text.RiscvMem;
import backend.riscv.text.RiscvText;
import backend.riscv.text.fake.FrameAddr;
import backend.riscv.text.fake.Li;
import backend.riscv.text.fake.Mv;

import java.util.ArrayList;
import java.util.List;

public final class FrameLowering {

    private static final Reg SP = PhysReg.of(Register.SP);
    private static final Reg RA = PhysReg.of(Register.RA);

    private static final Register SCRATCH = Register.T0;

    private FrameLowering() {
    }

    public static void run(RiscvModule module) {
        for (RiscvFunction function : module.getFunctions()) {
            lower(function);
        }
    }

    private static void lower(RiscvFunction function) {
        StackFrame frame = function.getFrame();

        FrameObject raSlot = frame.create(FrameObject.Kind.RA, 8);
        List<FrameObject> calleeSavedIntSlots = new ArrayList<>();
        List<Register> calleeSavedInt = new ArrayList<>(function.getUsedCalleeSavedInt());
        for (int i = 0; i < calleeSavedInt.size(); i++) {
            calleeSavedIntSlots.add(frame.create(FrameObject.Kind.CALLEE_SAVED, 8));
        }
        List<FrameObject> calleeSavedFloatSlots = new ArrayList<>();
        List<FloatRegister> calleeSavedFloat = new ArrayList<>(function.getUsedCalleeSavedFloat());
        for (int i = 0; i < calleeSavedFloat.size(); i++) {
            calleeSavedFloatSlots.add(frame.create(FrameObject.Kind.CALLEE_SAVED, 8));
        }

        int frameSize = assignOffsets(frame);
        frame.setFrameSize(frameSize);
        assignIncomingArgOffsets(frame, frameSize);

        emitPrologue(function, frameSize, raSlot,
                calleeSavedInt, calleeSavedIntSlots, calleeSavedFloat, calleeSavedFloatSlots);
        emitEpilogue(function, frameSize, raSlot,
                calleeSavedInt, calleeSavedIntSlots, calleeSavedFloat, calleeSavedFloatSlots);

        patchFrameOffsets(function);
        legalizeOffsets(function);
    }


    private static int assignOffsets(StackFrame frame) {
        int offset = frame.getOutgoingArgBytes();
        for (FrameObject.Kind kind : new FrameObject.Kind[]{
                FrameObject.Kind.RA,
                FrameObject.Kind.CALLEE_SAVED,
                FrameObject.Kind.SPILL,
                FrameObject.Kind.ALLOCA}) {
            for (FrameObject object : frame.getObjects()) {
                if (object.getKind() != kind) {
                    continue;
                }
                offset = StackFrame.alignTo(offset, object.getAlign());
                object.setOffset(offset);
                offset += object.getSize();
            }
        }
        return StackFrame.alignTo(offset, 16);
    }

    /** 传入的栈参数位于**调用者**帧内：sp 下移 frameSize 后，它们在 frameSize + index*8。 */
    private static void assignIncomingArgOffsets(StackFrame frame, int frameSize) {
        for (FrameObject object : frame.getObjects()) {
            if (object.getKind() == FrameObject.Kind.INCOMING_ARG) {
                object.setOffset(frameSize + object.getIncomingIndex() * 8);
            }
        }
    }

    private static void emitPrologue(RiscvFunction function, int frameSize, FrameObject raSlot,
                                     List<Register> calleeSavedInt, List<FrameObject> intSlots,
                                     List<FloatRegister> calleeSavedFloat,
                                     List<FrameObject> floatSlots) {
        List<RiscvText> prologue = new ArrayList<>();
        adjustStackPointer(prologue, -frameSize);
        prologue.add(new RiscvMem(RiscvMem.MemType.SD, RA, SP, raSlot.getOffset()));
        for (int i = 0; i < calleeSavedInt.size(); i++) {
            prologue.add(new RiscvMem(RiscvMem.MemType.SD,
                    PhysReg.of(calleeSavedInt.get(i)), SP, intSlots.get(i).getOffset()));
        }
        for (int i = 0; i < calleeSavedFloat.size(); i++) {
            prologue.add(new RiscvFloatMem(RiscvFloatMem.MemType.FSD,
                    PhysReg.of(calleeSavedFloat.get(i)), SP, floatSlots.get(i).getOffset()));
        }
        function.getEntryBlock().getInstructions().addAll(0, prologue);
    }

    private static void emitEpilogue(RiscvFunction function, int frameSize, FrameObject raSlot,
                                     List<Register> calleeSavedInt, List<FrameObject> intSlots,
                                     List<FloatRegister> calleeSavedFloat,
                                     List<FrameObject> floatSlots) {
        RiscvBlock epilogue = findEpilogueBlock(function);
        List<RiscvText> restore = new ArrayList<>();
        for (int i = 0; i < calleeSavedFloat.size(); i++) {
            restore.add(new RiscvFloatMem(RiscvFloatMem.MemType.FLD,
                    PhysReg.of(calleeSavedFloat.get(i)), SP, floatSlots.get(i).getOffset()));
        }
        for (int i = 0; i < calleeSavedInt.size(); i++) {
            restore.add(new RiscvMem(RiscvMem.MemType.LD,
                    PhysReg.of(calleeSavedInt.get(i)), SP, intSlots.get(i).getOffset()));
        }
        restore.add(new RiscvMem(RiscvMem.MemType.LD, RA, SP, raSlot.getOffset()));
        adjustStackPointer(restore, frameSize);
        epilogue.getInstructions().addAll(0, restore);
    }

    private static RiscvBlock findEpilogueBlock(RiscvFunction function) {
        for (RiscvBlock block : function.getBlocks()) {
            if (block.getLabel().equals(function.getEpilogueLabel())) {
                return block;
            }
        }
        throw new IllegalStateException("no epilogue block in " + function.getName());
    }

    private static void adjustStackPointer(List<RiscvText> out, int delta) {
        if (delta == 0) {
            return;
        }
        if (Imm.fitsImm12(delta)) {
            out.add(new RiscvBinary(RiscvBinary.BinaryType.ADDI, Register.SP, Register.SP, delta));
        } else {
            out.add(new Li(PhysReg.of(SCRATCH), delta));
            out.add(new RiscvBinary(RiscvBinary.BinaryType.ADD,
                    Register.SP, Register.SP, SCRATCH));
        }
    }

    private static void patchFrameOffsets(RiscvFunction function) {
        for (RiscvBlock block : function.getBlocks()) {
            List<RiscvText> rewritten = new ArrayList<>();
            for (RiscvText instruction : block.getInstructions()) {
                if (instruction instanceof RiscvMem mem && mem.getFrameObject() != null) {
                    mem.setOffset(mem.getFrameObject().getOffset());
                    rewritten.add(mem);
                } else if (instruction instanceof RiscvFloatMem mem
                        && mem.getFrameObject() != null) {
                    mem.setOffset(mem.getFrameObject().getOffset());
                    rewritten.add(mem);
                } else if (instruction instanceof FrameAddr frameAddr) {
                    lowerFrameAddr(frameAddr, rewritten);
                } else {
                    rewritten.add(instruction);
                }
            }
            block.replaceInstructions(rewritten);
        }
    }

    private static void lowerFrameAddr(FrameAddr frameAddr, List<RiscvText> out) {
        Reg rd = frameAddr.getRd();
        int offset = frameAddr.getFrameObject().getOffset();
        if (Imm.fitsImm12(offset)) {
            out.add(new RiscvBinary(RiscvBinary.BinaryType.ADDI, rd, SP, offset));
        } else {
            out.add(new Li(rd, offset));
            out.add(new RiscvBinary(RiscvBinary.BinaryType.ADD, rd, SP, rd));
        }
    }

    // ---- 大偏移合法化 -----------------------------------------------------

    private static void legalizeOffsets(RiscvFunction function) {
        for (RiscvBlock block : function.getBlocks()) {
            List<RiscvText> rewritten = new ArrayList<>();
            for (RiscvText instruction : block.getInstructions()) {
                if (instruction instanceof RiscvMem mem && !Imm.fitsImm12(mem.getOffset())) {
                    requireSpBase(mem.getBase(), mem);
                    legalizeIntMem(mem, rewritten);
                } else if (instruction instanceof RiscvFloatMem mem
                        && !Imm.fitsImm12(mem.getOffset())) {
                    requireSpBase(mem.getBase(), mem);
                    legalizeFloatMem(mem, rewritten);
                } else {
                    rewritten.add(instruction);
                }
            }
            block.replaceInstructions(rewritten);
        }
    }

    /**
     * 两条展开路径都以 {@code base == sp} 为前提：第 2 层借用 {@code rd} 时若 {@code rd == base}
     * 会先把基址冲掉，第 4 层三明治直接以 {@code sp} 重算地址。超出 imm12 的偏移只可能来自
     * 帧对象，而帧对象恒以不可分配的 {@code sp} 寻址 —— 把这个隐含前提写成显式契约。
     */
    private static void requireSpBase(Reg base, RiscvText instruction) {
        if (base != SP) {
            throw new IllegalStateException(
                    "large offset on non-sp base is unsupported: " + instruction);
        }
    }

    /** 整型 load 借用自身 rd（第 2 层）；store 无可借用的 def，走 sp 三明治（第 4 层）。 */
    private static void legalizeIntMem(RiscvMem mem, List<RiscvText> out) {
        int offset = mem.getOffset();
        if (mem.getType().isLoad()) {
            Reg rd = mem.getRd();
            out.add(new Li(rd, offset));
            out.add(new RiscvBinary(RiscvBinary.BinaryType.ADD, rd, mem.getBase(), rd));
            mem.setBase(rd);
            mem.setOffset(0);
            out.add(mem);
            return;
        }
        sandwich(out, mem.getRd(), scratchRegister -> {
            mem.setBase(scratchRegister);
            mem.setOffset(0);
            return mem;
        }, offset);
    }

    /** 浮点访存的地址必须落在整型寄存器，fd 借不了，一律走 sp 三明治。 */
    private static void legalizeFloatMem(RiscvFloatMem mem, List<RiscvText> out) {
        int offset = mem.getOffset();
        sandwich(out, null, scratchRegister -> {
            mem.setBase(scratchRegister);
            mem.setOffset(0);
            return mem;
        }, offset);
    }

    /**
     * sp：临时压栈换出一个整型寄存器当 scratch，
     */
    private static void sandwich(List<RiscvText> out, Reg avoid,
                                 java.util.function.Function<Reg, RiscvText> body, int offset) {
        Reg scratch = pickScratch(avoid);
        out.add(new RiscvBinary(RiscvBinary.BinaryType.ADDI, Register.SP, Register.SP, -16));
        out.add(new RiscvMem(RiscvMem.MemType.SD, scratch, SP, 0));
        out.add(new Li(scratch, offset + 16));
        out.add(new RiscvBinary(RiscvBinary.BinaryType.ADD, scratch, SP, scratch));
        out.add(body.apply(scratch));
        out.add(new RiscvMem(RiscvMem.MemType.LD, scratch, SP, 0));
        out.add(new RiscvBinary(RiscvBinary.BinaryType.ADDI, Register.SP, Register.SP, 16));
    }

    private static Reg pickScratch(Reg avoid) {
        for (Register candidate : new Register[]{
                Register.T0, Register.T1, Register.T2, Register.T3}) {
            Reg reg = PhysReg.of(candidate);
            if (reg != avoid) {
                return reg;
            }
        }
        throw new IllegalStateException("no scratch register available");
    }

    /** 分配后可能出现 {@code mv rd, rd} 这类空拷贝，一趟线性扫描删除。 */
    public static void removeRedundantMoves(RiscvModule module) {
        for (RiscvFunction function : module.getFunctions()) {
            for (RiscvBlock block : function.getBlocks()) {
                block.getInstructions().removeIf(FrameLowering::isNoopMove);
            }
        }
    }

    private static boolean isNoopMove(RiscvText instruction) {
        if (instruction instanceof Mv move) {
            return move.getRd() == move.getRs();
        }
        if (instruction instanceof backend.riscv.text.RiscvFloatMv move && move.isMove()) {
            return move.defs().equals(move.uses());
        }
        return false;
    }
}