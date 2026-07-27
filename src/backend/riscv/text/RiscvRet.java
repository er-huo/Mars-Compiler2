package backend.riscv.text;

public class RiscvRet extends RiscvText {

    @Override
    public boolean isTerminator() {
        return true;
    }

    @Override
    public String toString() {
        return "ret";
    }
}