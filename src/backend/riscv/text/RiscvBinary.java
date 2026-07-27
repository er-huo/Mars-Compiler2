package backend.riscv.text;

import backend.riscv.PhysReg;
import backend.riscv.Reg;
import backend.riscv.Register;

import java.util.List;

public class RiscvBinary extends RiscvText {
    public enum BinaryType {
        ADD, ADDW, SUB, SUBW, MUL, MULW, DIV, DIVW, REM, REMW,
        SLL, SLLW, SRL, SRA, AND, OR, XOR,
        ADDI, SLLI, SRLI, SRAI, ANDI, ORI, XORI, SLT, SLTI,
        ADDIW, SLLIW, SRLIW, SRAIW
    }

    private final BinaryType type;
    private Reg rd;
    private Reg rs1;
    private Reg rs2;
    private final Integer imm;

    public RiscvBinary(BinaryType type, Reg rd, Reg rs1, Reg rs2) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = rs2;
        this.imm = null;
    }

    public RiscvBinary(BinaryType type, Reg rd, Reg rs1, int imm) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = null;
        this.imm = imm;
    }

    public RiscvBinary(BinaryType type, Register rd, Register rs1, Register rs2) {
        this(type, PhysReg.of(rd), PhysReg.of(rs1), PhysReg.of(rs2));
    }

    public RiscvBinary(BinaryType type, Register rd, Register rs1, int imm) {
        this(type, PhysReg.of(rd), PhysReg.of(rs1), imm);
    }

    public BinaryType getType() {
        return type;
    }

    public Reg getRd() {
        return rd;
    }

    public Reg getRs1() {
        return rs1;
    }

    public Reg getRs2() {
        return rs2;
    }

    /** 立即数形式返回立即数，寄存器形式返回 null。 */
    public Integer getImm() {
        return imm;
    }

    @Override
    public List<Reg> defs() {
        return regs(rd);
    }

    @Override
    public List<Reg> uses() {
        return regs(rs1, rs2);
    }

    @Override
    public void replaceReg(Reg oldReg, Reg newReg) {
        rd = replaced(rd, oldReg, newReg);
        rs1 = replaced(rs1, oldReg, newReg);
        rs2 = replaced(rs2, oldReg, newReg);
    }

    @Override
    public String toString() {
        String op = type.toString().toLowerCase();
        if (imm == null) {
            return op + " " + rd + ", " + rs1 + ", " + rs2;
        }
        return op + " " + rd + ", " + rs1 + ", " + imm;
    }
}