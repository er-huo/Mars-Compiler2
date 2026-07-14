package backend.riscv.text;

import backend.riscv.Register;

public class RiscvBinary extends RiscvText {
    public enum BinaryType {
        ADD, ADDW, SUB, SUBW, MUL, MULW, DIV, DIVW, REM, REMW,
        SLL, SLLW, SRL, SRA, AND, OR, XOR,
        ADDI, SLLI, SRLI, SRAI, ANDI, ORI, XORI, SLT, SLTI
    }

    private final BinaryType type;
    private final Register rd;
    private final Register rs1;
    private final Register rs2;
    private final Integer imm;

    public RiscvBinary(BinaryType type, Register rd, Register rs1, Register rs2) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = rs2;
        this.imm = null;
    }

    public RiscvBinary(BinaryType type, Register rd, Register rs1, int imm) {
        this.type = type;
        this.rd = rd;
        this.rs1 = rs1;
        this.rs2 = null;
        this.imm = imm;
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