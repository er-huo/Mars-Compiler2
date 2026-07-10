package midend;

import CLI.CompileSession;
import CLI.End;
import frontend.ast.CompUnit;
import midend.llvm.IrBuilder;
import midend.llvm.frame.IrModule;
import midend.visitor.Visitor;
import util.IO;

import java.io.IOException;

public class MidEnd extends End {
    private CompUnit compUnit;

    public MidEnd(CompileSession session) {
        super(session);
    }

    public void setCompUnit(CompUnit compUnit) {
        this.compUnit = compUnit;
    }

    @Override
    public void work() throws IOException {
        Visitor.visit(compUnit);
        IrModule irModule = IrBuilder.getIrModule();
        dump(IO.Type.IR, irModule);
    }
}
