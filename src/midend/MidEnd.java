package midend;

import CLI.CompileSession;
import CLI.End;
import frontend.ast.CompUnit;
import midend.llvm.IrBuilder;
import midend.llvm.frame.IrModule;
import midend.visitor.Visitor;
import pass.PassManager;
import util.IO;

import java.io.IOException;

public class MidEnd extends End {
    private CompUnit compUnit;
    IrModule irModule;

    public MidEnd(CompileSession session) {
        super(session);
    }

    public void setCompUnit(CompUnit compUnit) {
        this.compUnit = compUnit;
    }

    public IrModule getIrModule() {
        return irModule;
    }

    @Override
    public void work() throws IOException {
        Visitor.visit(compUnit);
        IrModule irModule = IrBuilder.getIrModule();

        PassManager.run(getSession(), irModule);

        dump(IO.Type.IR, irModule);
        this.irModule = irModule;
    }
}
