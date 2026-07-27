package backend;

import CLI.CompileSession;
import CLI.End;
import CLI.OptLevel;
import backend.lower.FrameLowering;
import backend.lower.Translator;
import backend.regalloc.GraphColoringAllocator;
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
        boolean optimize = getSession().getOptions().level() == OptLevel.O1;

        riscvModule = new Translator(optimize).translate(irModule);

        if (optimize) {
            GraphColoringAllocator.run(riscvModule);
        } else {
            TrivialAllocator.run(riscvModule);
        }

        FrameLowering.run(riscvModule);
        FrameLowering.removeRedundantMoves(riscvModule);

        dump(IO.Type.TARGET, riscvModule);
    }

    public RiscvModule getRiscvModule() {
        return riscvModule;
    }
}