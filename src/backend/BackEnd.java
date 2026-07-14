package backend;

import CLI.CompileSession;
import CLI.End;
import midend.llvm.frame.IrModule;
import util.IO;

import java.io.IOException;

public class BackEnd extends End {
    private IrModule irModule;
    private RiscvModule riscvModule;

    public BackEnd(CompileSession session) {
        super(session);
    }

    public void setIrModule(IrModule irModule) {
        this.irModule = irModule;
    }

    @Override
    public void work() throws IOException {
        Translator translator = Translator.getInstance();
        translator.translate(irModule);
        riscvModule = RiscvBuilder.getModule();
        dump(IO.Type.TARGET, riscvModule);
    }

    public RiscvModule getRiscvModule() {
        return riscvModule;
    }
}