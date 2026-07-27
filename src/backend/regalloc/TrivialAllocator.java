package backend.regalloc;

import backend.riscv.FloatRegister;
import backend.riscv.FrameObject;
import backend.riscv.frame.RiscvBlock;
import backend.riscv.frame.RiscvFunction;
import backend.riscv.frame.RiscvModule;
import backend.riscv.frame.StackFrame;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;
import backend.riscv.VirtReg;
import backend.riscv.text.RiscvMem;
import backend.riscv.text.RiscvFloatMem;
import backend.riscv.text.RiscvText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * `-O0` 的平凡分配器：每个虚拟寄存器直接落一个栈槽，用前 load、算完 store，
 * 临时寄存器在 t0-t2 / ft0-ft2 里轮转。
 */
public final class TrivialAllocator {

    private static final Register[] INT_SCRATCH = {Register.T0, Register.T1, Register.T2};
    private static final FloatRegister[] FLOAT_SCRATCH =
            {FloatRegister.FT0, FloatRegister.FT1, FloatRegister.FT2};
    private static final Reg SP = PhysReg.of(Register.SP);

    private TrivialAllocator() {
    }

    public static void run(RiscvModule module) {
        for (RiscvFunction function : module.getFunctions()) {
            allocate(function);
        }
    }

    private static void allocate(RiscvFunction function) {
        Map<VirtReg, FrameObject> slots = new HashMap<>();
        for (RiscvBlock block : function.getBlocks()) {
            List<RiscvText> rewritten = new ArrayList<>();
            for (RiscvText instruction : block.getInstructions()) {
                rewriteInstruction(function, slots, instruction, rewritten);
            }
            block.replaceInstructions(rewritten);
        }
    }

    private static void rewriteInstruction(RiscvFunction function,
                                           Map<VirtReg, FrameObject> slots,
                                           RiscvText instruction,
                                           List<RiscvText> out) {
        Map<VirtReg, Reg> assigned = new HashMap<>();
        int intIndex = 0;
        int floatIndex = 0;

        // 使用：先从栈槽装入临时寄存器。
        for (Reg use : List.copyOf(instruction.uses())) {
            if (!(use instanceof VirtReg virtReg) || assigned.containsKey(virtReg)) {
                continue;
            }
            Reg scratch = virtReg.isFloat()
                    ? PhysReg.of(FLOAT_SCRATCH[floatIndex++])
                    : PhysReg.of(INT_SCRATCH[intIndex++]);
            assigned.put(virtReg, scratch);
            out.add(loadSlot(scratch, slotOf(function, slots, virtReg), virtReg.width()));
        }

        // 定义：结果先算进临时寄存器，指令之后写回栈槽。
        List<RiscvText> stores = new ArrayList<>();
        for (Reg def : List.copyOf(instruction.defs())) {
            if (!(def instanceof VirtReg virtReg)) {
                continue;
            }
            Reg scratch = assigned.get(virtReg);
            if (scratch == null) {
                scratch = virtReg.isFloat()
                        ? PhysReg.of(FLOAT_SCRATCH[floatIndex++])
                        : PhysReg.of(INT_SCRATCH[intIndex++]);
                assigned.put(virtReg, scratch);
            }
            stores.add(storeSlot(scratch, slotOf(function, slots, virtReg), virtReg.width()));
        }

        for (Map.Entry<VirtReg, Reg> entry : assigned.entrySet()) {
            instruction.replaceReg(entry.getKey(), entry.getValue());
        }
        out.add(instruction);
        out.addAll(stores);
    }

    private static FrameObject slotOf(RiscvFunction function,
                                      Map<VirtReg, FrameObject> slots, VirtReg reg) {
        return slots.computeIfAbsent(reg, key ->
                function.getFrame().create(FrameObject.Kind.SPILL, bytesOf(key.width())));
    }

    static RiscvText loadSlot(Reg dst, FrameObject slot, VirtReg.Width width) {
        return switch (width) {
            case W -> new RiscvMem(RiscvMem.MemType.LW, dst, SP, slot);
            case D -> new RiscvMem(RiscvMem.MemType.LD, dst, SP, slot);
            case F -> new RiscvFloatMem(RiscvFloatMem.MemType.FLW, dst, SP, slot);
        };
    }

    static RiscvText storeSlot(Reg src, FrameObject slot, VirtReg.Width width) {
        return switch (width) {
            case W -> new RiscvMem(RiscvMem.MemType.SW, src, SP, slot);
            case D -> new RiscvMem(RiscvMem.MemType.SD, src, SP, slot);
            case F -> new RiscvFloatMem(RiscvFloatMem.MemType.FSW, src, SP, slot);
        };
    }

    static int bytesOf(VirtReg.Width width) {
        return width == VirtReg.Width.D ? 8 : 4;
    }
}