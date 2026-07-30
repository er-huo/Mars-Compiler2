package backend.lower;

import backend.riscv.Imm;
import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;
import backend.riscv.VirtReg;
import backend.riscv.text.RiscvBinary;
import backend.riscv.text.RiscvCompareBranch;
import backend.riscv.text.RiscvUnary;
import backend.riscv.text.fake.Li;
import midend.llvm.IrValue;
import midend.llvm.constant.basic.IrBoolValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.instr.branch.BrInst;
import midend.llvm.instr.cal.BinaryOperator;
import midend.llvm.instr.cal.CmpInst;

final class InstructionSelector {

    private static final Reg ZERO = PhysReg.of(Register.ZERO);

    private final Translator translator;

    InstructionSelector(Translator translator) {
        this.translator = translator;
    }

    /**
     * 能移位就绝不乘，能魔数就绝不真除。
     * 命中返回 true（结果已登记），否则回落 Translator 的通用路径。
     */
    boolean selectBinary(BinaryOperator binary) {
        return selectPowerOfTwoDivRem(binary)
                || selectMagicDivRem(binary)
                || selectConstantMultiply(binary)
                || selectImmediateAddSub(binary)
                || selectImmediateBitwise(binary);
    }

    /**
     * i32 常量乘法 → 移位。只接受乘数为 {@code 0}、{@code ±1}、{@code ±2^k}。
     * 用 32 位 {@code slliw}（见类注释的宽度约定）。
     */
    private boolean selectConstantMultiply(BinaryOperator binary) {
        if (binary.getOpType() != BinaryOperator.OpType.MUL) {
            return false;
        }
        IrValue value = binary.getLhs();
        Integer constant = constantOf(binary.getRhs());
        if (constant == null) {
            constant = constantOf(binary.getLhs());
            value = binary.getRhs();
        }
        if (constant == null) {
            return false;
        }
        int multiplier = constant;
        long magnitude = Math.abs((long) multiplier);
        boolean powerOfTwo = multiplier == 0 || magnitude == 1
                || (magnitude & (magnitude - 1)) == 0;
        if (!powerOfTwo) {
            return selectShiftAddMultiply(binary, value, multiplier, magnitude);
        }

        if (multiplier == 0) {
            translator.bind(binary, ZERO);
            return true;
        }
        Reg source = translator.operand(value);
        if (multiplier == 1) {
            translator.bind(binary, source);
            return true;
        }
        VirtReg dst = translator.define(binary);
        if (magnitude == 1) {
            emit(new RiscvUnary(RiscvUnary.UnaryType.NEGW, dst, source));
            return true;
        }
        emit(new RiscvBinary(RiscvBinary.BinaryType.SLLIW, dst, source,
                Long.numberOfTrailingZeros(magnitude)));
        if (multiplier < 0 && multiplier != Integer.MIN_VALUE) {
            emit(new RiscvUnary(RiscvUnary.UnaryType.NEGW, dst, dst));
        }
        return true;
    }

    private boolean selectShiftAddMultiply(BinaryOperator binary, IrValue value,
                                           int multiplier, long magnitude) {
        long lower = magnitude - 1;
        long upper = magnitude + 1;
        boolean minusOne = lower > 1 && (lower & (lower - 1)) == 0;   // |m| = 2^k + 1
        boolean plusOne = (upper & (upper - 1)) == 0;                 // |m| = 2^k - 1
        if (!minusOne && !plusOne) {
            return false;
        }
        long shift = Long.numberOfTrailingZeros(minusOne ? lower : upper);

        Reg source = translator.operand(value);
        VirtReg shifted = newIntReg();
        emit(new RiscvBinary(RiscvBinary.BinaryType.SLLIW, shifted, source, (int) shift));
        VirtReg dst = translator.define(binary);
        emit(new RiscvBinary(
                minusOne ? RiscvBinary.BinaryType.ADDW : RiscvBinary.BinaryType.SUBW,
                dst, shifted, source));
        if (multiplier < 0) {
            emit(new RiscvUnary(RiscvUnary.UnaryType.NEGW, dst, dst));
        }
        return true;
    }

    /**
     * 有符号 2 的幂 {@code div/rem} → 移位 + 偏置，避开 BOOM 上几十拍不可流水的
     * {@code divw/remw}。
     *
     * <p>有符号除法向零取整，算术右移向负无穷取整，负数差 1。设 {@code x} 是已符号扩展
     * 到 64 位的 i32、{@code k = log2(|d|)}：
     * <pre>
     *   bias = (uint64)x >> (64 - k)     // 非负得 0，负数得 2^k - 1
     *   q    = (x + bias) >> k
     *   r    = ((x + bias) &amp; (2^k - 1)) - bias
     * </pre>
     * 因为 x 的高 32 位复制了符号位，{@code srli x, 64-k} 恰好把符号位铺成 bias。
     */
    private boolean selectPowerOfTwoDivRem(BinaryOperator binary) {
        BinaryOperator.OpType op = binary.getOpType();
        if (op != BinaryOperator.OpType.SDIV && op != BinaryOperator.OpType.SREM) {
            return false;
        }
        Integer constant = constantOf(binary.getRhs());
        if (constant == null) {
            return false;
        }
        int divisor = constant;
        long magnitude = Math.abs((long) divisor);
        if (magnitude == 0 || (magnitude & (magnitude - 1)) != 0) {
            return false;
        }
        int shift = Long.numberOfTrailingZeros(magnitude);

        if (shift == 0) {
            if (op == BinaryOperator.OpType.SREM) {
                translator.bind(binary, ZERO);
                return true;
            }
            Reg x = translator.operand(binary.getLhs());
            if (divisor > 0) {
                translator.bind(binary, x);
                return true;
            }
            emit(new RiscvUnary(RiscvUnary.UnaryType.NEGW, translator.define(binary), x));
            return true;
        }

        Reg x = translator.operand(binary.getLhs());
        VirtReg bias = newIntReg();
        VirtReg biased = newIntReg();
        emit(new RiscvBinary(RiscvBinary.BinaryType.SRLI, bias, x, 64 - shift));
        emit(new RiscvBinary(RiscvBinary.BinaryType.ADDW, biased, x, bias));

        if (op == BinaryOperator.OpType.SDIV) {
            if (divisor > 0) {
                emit(new RiscvBinary(RiscvBinary.BinaryType.SRAIW,
                        translator.define(binary), biased, shift));
            } else {
                VirtReg quotient = newIntReg();
                emit(new RiscvBinary(RiscvBinary.BinaryType.SRAIW, quotient, biased, shift));
                emit(new RiscvBinary(RiscvBinary.BinaryType.SUBW,
                        translator.define(binary), ZERO, quotient));
            }
            return true;
        }

        // 取模：掩掉低 k 位后减回偏置，结果与被除数同号（与除数符号无关）。
        VirtReg masked = newIntReg();
        long mask = magnitude - 1;
        if (mask <= Imm.IMM12_MAX) {
            emit(new RiscvBinary(RiscvBinary.BinaryType.ANDI, masked, biased, (int) mask));
        } else {
            VirtReg shifted = newIntReg();
            emit(new RiscvBinary(RiscvBinary.BinaryType.SLLI, shifted, biased, 64 - shift));
            emit(new RiscvBinary(RiscvBinary.BinaryType.SRLI, masked, shifted, 64 - shift));
        }
        emit(new RiscvBinary(RiscvBinary.BinaryType.SUBW,
                translator.define(binary), masked, bias));
        return true;
    }

    /**
     * 一般常量除法/取模 → Granlund–Montgomery 魔数乘 + 算术右移，避开 {@code divw}。
     * 仅对 {@code |d| >= 2} 且非 2 的幂启用（2 的幂由上一层特化吃掉）。
     */
    private boolean selectMagicDivRem(BinaryOperator binary) {
        BinaryOperator.OpType op = binary.getOpType();
        if (op != BinaryOperator.OpType.SDIV && op != BinaryOperator.OpType.SREM) {
            return false;
        }
        Integer constant = constantOf(binary.getRhs());
        if (constant == null) {
            return false;
        }
        int divisor = constant;
        long magnitude = Math.abs((long) divisor);
        if (magnitude < 2 || (magnitude & (magnitude - 1)) == 0) {
            return false;
        }

        Reg x = translator.operand(binary.getLhs());
        if (op == BinaryOperator.OpType.SDIV) {
            emitMagicQuotient(x, divisor, translator.define(binary));
            return true;
        }
        Reg quotient = emitMagicQuotient(x, divisor, newIntReg());
        VirtReg divisorReg = newIntReg();
        VirtReg product = newIntReg();
        emit(new Li(divisorReg, divisor));
        emit(new RiscvBinary(RiscvBinary.BinaryType.MULW, product, quotient, divisorReg));
        emit(new RiscvBinary(RiscvBinary.BinaryType.SUBW,
                translator.define(binary), x, product));            // r = x - q*d
        return true;
    }

    /**
     * 发射 {@code x / divisor} 的魔数序列，商写入 dst 并返回之。
     *
     * <p>不需要额外的 {@code sext.w}：i32 在寄存器里已是符号扩展的规范形式。
     * 也不需要「除数为负时对商取负」——除数的符号已吸收进魔数系数。
     */
    private Reg emitMagicQuotient(Reg x, int divisor, VirtReg dst) {
        SignedMagic magic = signedMagic(divisor);
        VirtReg multiplier = newIntReg();
        VirtReg product = translator.function().newPointerVirtReg();
        VirtReg high = newIntReg();
        emit(new Li(multiplier, magic.multiplier()));
        // 两个操作数都已符号扩展到 64 位，故 64 位 mul 得到精确乘积，
        // srai 32 取出高 32 位且自带符号扩展。
        emit(new RiscvBinary(RiscvBinary.BinaryType.MUL, product, x, multiplier));
        emit(new RiscvBinary(RiscvBinary.BinaryType.SRAI, high, product, 32));

        Reg adjusted = high;
        if (divisor > 0 && magic.multiplier() < 0) {
            VirtReg fixed = newIntReg();
            emit(new RiscvBinary(RiscvBinary.BinaryType.ADDW, fixed, high, x));
            adjusted = fixed;
        } else if (divisor < 0 && magic.multiplier() > 0) {
            VirtReg fixed = newIntReg();
            emit(new RiscvBinary(RiscvBinary.BinaryType.SUBW, fixed, high, x));
            adjusted = fixed;
        }

        VirtReg shifted = newIntReg();
        VirtReg sign = newIntReg();
        emit(new RiscvBinary(RiscvBinary.BinaryType.SRAIW, shifted, adjusted, magic.shift()));
        emit(new RiscvBinary(RiscvBinary.BinaryType.SRLIW, sign, shifted, 31));
        emit(new RiscvBinary(RiscvBinary.BinaryType.ADDW, dst, shifted, sign));
        return dst;
    }

    private record SignedMagic(int multiplier, int shift) { }

    /** Granlund–Montgomery 魔数系数（Hacker's Delight 图 10-1 的最小 p/q 迭代）。 */
    private static SignedMagic signedMagic(int divisor) {
        long ad = Math.abs((long) divisor);
        long t = (1L << 31) + ((divisor >>> 31) & 1);
        long anc = t - 1 - t % ad;
        int p = 31;
        long q1 = (1L << p) / anc;
        long r1 = (1L << p) - q1 * anc;
        long q2 = (1L << p) / ad;
        long r2 = (1L << p) - q2 * ad;
        long delta;
        do {
            p++;
            q1 *= 2;
            r1 *= 2;
            if (r1 >= anc) {
                q1++;
                r1 -= anc;
            }
            q2 *= 2;
            r2 *= 2;
            if (r2 >= ad) {
                q2++;
                r2 -= ad;
            }
            delta = ad - r2;
        } while (q1 < delta || (q1 == delta && r1 == 0));
        int multiplier = (int) (q2 + 1);
        return new SignedMagic(divisor < 0 ? -multiplier : multiplier, p - 32);
    }

    /** 按位与/或的常量操作数 → {@code andi} / {@code ori}，省掉一条 {@code li}。 */
    private boolean selectImmediateBitwise(BinaryOperator binary) {
        RiscvBinary.BinaryType type = switch (binary.getOpType()) {
            case AND -> RiscvBinary.BinaryType.ANDI;
            case OR -> RiscvBinary.BinaryType.ORI;
            default -> null;
        };
        if (type == null) {
            return false;
        }
        // 可交换，两侧常量都吃
        Integer constant = constantOf(binary.getRhs());
        IrValue source = binary.getLhs();
        if (constant == null) {
            constant = constantOf(binary.getLhs());
            source = binary.getRhs();
        }
        if (constant == null || constant < Imm.IMM12_MIN || constant > Imm.IMM12_MAX) {
            return false;
        }
        emit(new RiscvBinary(type, translator.define(binary),
                translator.operand(source), (int) constant));
        return true;
    }

    /** i32 常量加减 → {@code addiw}，把 {@code li + addw/subw} 两条压成一条。 */
    private boolean selectImmediateAddSub(BinaryOperator binary) {
        IrValue source;
        long immediate;
        switch (binary.getOpType()) {
            case ADD -> {                                   // 可交换，左右常量都吃
                Integer constant = constantOf(binary.getRhs());
                if (constant != null) {
                    source = binary.getLhs();
                } else {
                    constant = constantOf(binary.getLhs());
                    if (constant == null) {
                        return false;
                    }
                    source = binary.getRhs();
                }
                immediate = constant;
            }
            case SUB -> {                                   // 仅右常量
                Integer constant = constantOf(binary.getRhs());
                if (constant == null) {
                    return false;
                }
                source = binary.getLhs();
                immediate = -(long) constant;
            }
            default -> {
                return false;
            }
        }
        if (immediate < Imm.IMM12_MIN || immediate > Imm.IMM12_MAX) {
            return false;
        }
        Reg register = translator.operand(source);
        if (immediate == 0) {
            translator.bind(binary, register);
            return true;
        }
        emit(new RiscvBinary(RiscvBinary.BinaryType.ADDIW,
                translator.define(binary), register, (int) immediate));
        return true;
    }

    Reg scaleIndex(Reg index, int elemSize, boolean optimize) {
        if (optimize && elemSize == 1) {
            return index;
        }
        if (optimize && elemSize > 0 && (elemSize & (elemSize - 1)) == 0) {
            VirtReg scaled = translator.function().newPointerVirtReg();
            emit(new RiscvBinary(RiscvBinary.BinaryType.SLLI, scaled, index,
                    Integer.numberOfTrailingZeros(elemSize)));
            return scaled;
        }
        VirtReg size = translator.function().newPointerVirtReg();
        VirtReg scaled = translator.function().newPointerVirtReg();
        emit(new Li(size, elemSize));
        emit(new RiscvBinary(RiscvBinary.BinaryType.MUL, scaled, index, size));
        return scaled;
    }

    CmpInst fusableCmp(BrInst br) {
        if (!(br.getCond() instanceof CmpInst cmp)
                || cmp.getCmpType() != CmpInst.CmpType.ICMP
                || cmp.getBlock() != br.getBlock()
                || cmp.getUses().size() != 1) {
            return null;
        }
        return switch (cmp.getOpType()) {
            case EQ, NE, SLT, SGT, SLE, SGE -> cmp;
            default -> null;
        };
    }

    boolean isFusedIntoBranch(CmpInst cmp) {
        return cmp.getUses().size() == 1
                && cmp.getUses().getFirst().getUser() instanceof BrInst br
                && fusableCmp(br) == cmp;
    }

    /** {@code SGT}/{@code SLE} 交换操作数复用 {@code blt}/{@code bge}，不发额外指令。 */
    void emitCompareBranch(CmpInst cmp, String target) {
        Reg lhs = translator.operand(cmp.getLhs());
        Reg rhs = translator.operand(cmp.getRhs());
        RiscvCompareBranch.BranchType type;
        Reg rs1 = lhs;
        Reg rs2 = rhs;
        switch (cmp.getOpType()) {
            case EQ -> type = RiscvCompareBranch.BranchType.BEQ;
            case NE -> type = RiscvCompareBranch.BranchType.BNE;
            case SLT -> type = RiscvCompareBranch.BranchType.BLT;
            case SGE -> type = RiscvCompareBranch.BranchType.BGE;
            case SGT -> {
                type = RiscvCompareBranch.BranchType.BLT;
                rs1 = rhs;
                rs2 = lhs;
            }
            case SLE -> {
                type = RiscvCompareBranch.BranchType.BGE;
                rs1 = rhs;
                rs2 = lhs;
            }
            default -> throw new IllegalStateException("unfusable predicate " + cmp.getOpType());
        }
        emit(new RiscvCompareBranch(type, rs1, rs2, target));
    }


    /** 编译期常量则返回其值，否则返回 null。 */
    static Integer constantOf(IrValue value) {
        if (value instanceof IrIntValue intValue) {
            return intValue.getValue();
        }
        if (value instanceof IrBoolValue boolValue) {
            return boolValue.getValue();
        }
        return null;
    }

    private void emit(backend.riscv.text.RiscvText instruction) {
        translator.emit(instruction);
    }

    private VirtReg newIntReg() {
        return translator.function().newIntVirtReg();
    }
}