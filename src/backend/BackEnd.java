package backend;

import CLI.CompileSession;
import CLI.End;
import backend.lower.FrameLowering;
import backend.lower.Translator;
import backend.regalloc.TrivialAllocator;
import backend.riscv.frame.RiscvModule;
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
        riscvModule = new Translator().translate(irModule);

        TrivialAllocator.run(riscvModule);

        FrameLowering.run(riscvModule);
        FrameLowering.removeRedundantMoves(riscvModule);

        dump(IO.Type.TARGET, riscvModule);
    }

    public RiscvModule getRiscvModule() {
        return riscvModule;
    }
}