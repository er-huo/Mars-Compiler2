package backend;

import backend.riscv.FloatRegister;
import backend.riscv.Register;
import backend.riscv.data.RiscvData;
import backend.riscv.text.RiscvBinary;
import backend.riscv.text.RiscvFloatMem;
import backend.riscv.text.RiscvFloatMv;
import backend.riscv.text.RiscvMem;
import backend.riscv.text.RiscvText;
import backend.riscv.text.fake.La;
import backend.riscv.text.fake.Li;
import backend.riscv.text.fake.Mv;
import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrBoolValue;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.global.IrGlobalString;
import midend.llvm.instr.memory.AllocaInst;

public class RiscvBuilder {
    private static RiscvModule module = new RiscvModule();
    private static StackFrame curFrame;
    private static Register T3 = Register.T3;

    public static RiscvModule getModule() {
        return module;
    }

    public static void setCurFrame(StackFrame frame) {
        curFrame = frame;
    }

    public static void addText(RiscvText text) {
        module.addText(text);
    }

    public static void addData(RiscvData data) {
        module.addData(data);
    }

    public static void loadValueToRegister(IrValue value, Register reg) {
        if (value instanceof IrIntValue intValue) {
            addText(new Li(reg, intValue.getValue()));
            return;
        }
        if (value instanceof IrBoolValue boolValue) {
            addText(new Li(reg, boolValue.getValue()));
            return;
        }
        if (value instanceof IrGlobalValue globalValue) {
            addText(new La(reg, label(globalValue.getName())));
            addText(new RiscvMem(RiscvMem.MemType.LW, reg, reg, 0));
            return;
        }
        int offset = slotOf(value);
        RiscvMem.MemType memType = value.getType().isPointer()
                ? RiscvMem.MemType.LD : RiscvMem.MemType.LW;
        mem(memType, reg, Register.SP, offset);
    }

    public static void loadAddressToRegister(IrValue value, Register reg) {
        if (value instanceof IrGlobalValue globalValue) {
            addText(new La(reg, label(globalValue.getName())));
            return;
        }
        if (value instanceof IrGlobalString globalString) {
            addText(new La(reg, label(globalString.getName())));
            return;
        }
        if (value instanceof AllocaInst) {
            addi(reg, Register.SP, slotOf(value));
            return;
        }
        // 指针形参、gep 结果
        int offset = slotOf(value);
        mem(RiscvMem.MemType.LD, reg, Register.SP, offset);
    }

    public static void storeRegisterToSlot(IrValue value, Register reg) {
        int offset = slotOf(value);
        RiscvMem.MemType memType = value.getType().isPointer()
                ? RiscvMem.MemType.SD : RiscvMem.MemType.SW;
        mem(memType, reg, Register.SP, offset);
    }

    public static void loadFloatToRegister(IrValue value, FloatRegister freg, Register tmp) {
        if (value instanceof IrFloatValue floatValue) {
            int bits = Float.floatToRawIntBits(floatValue.getValue());
            addText(new Li(tmp, bits));
            addText(RiscvFloatMv.fromInt(freg, tmp));
            return;
        }
        if (value instanceof IrGlobalValue globalValue) {
            addText(new La(tmp, label(globalValue.getName())));
            addText(new RiscvFloatMem(RiscvFloatMem.MemType.FLW, freg, tmp, 0));
            return;
        }
        int offset = slotOf(value);
        floatMem(RiscvFloatMem.MemType.FLW, freg, Register.SP, offset);
    }

    public static void storeFloatToSlot(IrValue value, FloatRegister freg) {
        int offset = slotOf(value);
        floatMem(RiscvFloatMem.MemType.FSW, freg, Register.SP, offset);
    }

    private static int slotOf(IrValue value) {
        Integer offset = curFrame.getOffset(value);
        if (offset == null) {
            offset = curFrame.allocate(value, TypeSize.sizeOf(value.getType()));
        }
        return offset;
    }

    public static String label(String irName) {
        return irName.startsWith("@") ? irName.substring(1) : irName;
    }

    public static boolean isImm12(int imm) {
        return imm >= -2048 && imm <= 2047;
    }

    public static void addi(Register rd, Register rs, int imm) {
        if (isImm12(imm)) {
            addText(new RiscvBinary(RiscvBinary.BinaryType.ADDI, rd, rs, imm));
        } else {
            addText(new Li(T3, imm));
            addText(new RiscvBinary(RiscvBinary.BinaryType.ADD, rd, rs, Register.T3));
        }
    }

    public static void mem(RiscvMem.MemType type, Register rd, Register base, int offset) {
        if (isImm12(offset)) {
            addText(new RiscvMem(type, rd, base, offset));
        } else {
            addText(new Li(T3, offset));
            addText(new RiscvBinary(RiscvBinary.BinaryType.ADD, T3, base, T3));
            addText(new RiscvMem(type, rd, T3, 0));
        }
    }

    public static void floatMem(RiscvFloatMem.MemType type, FloatRegister fd, Register base, int offset) {
        if (isImm12(offset)) {
            addText(new RiscvFloatMem(type, fd, base, offset));
        } else {
            addText(new Li(T3, offset));
            addText(new RiscvBinary(RiscvBinary.BinaryType.ADD, T3, base, T3));
            addText(new RiscvFloatMem(type, fd, T3, 0));
        }
    }
}