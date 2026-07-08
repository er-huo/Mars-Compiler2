package midend;

import CLI.CompileSession;
import CLI.End;
import frontend.ast.CompUnit;
import midend.llvm.frame.IrModule;
import midend.llvm.instr.IrInstruction;
import midend.symbol.SymbolManager;
import midend.visitor.Visitor;
import util.IO;

import java.io.IOException;

public class MidEnd extends End {
    private CompUnit compUnit;
    private IrModule irModule = new IrModule();

    public MidEnd(CompileSession session) {
        super(session);
    }

    public void setCompUnit(CompUnit compUnit) {
        this.compUnit = compUnit;
    }

    public IrModule getIrModule(IrModule irModule) {
        return irModule;
    }

    @Override
    public void work() throws IOException {
        Visitor.setIrModule(irModule);
        SymbolManager.setIrModule(irModule);
        Visitor.visit(compUnit);

        dump(IO.Type.IR, irModule);
        log(irModule);

        IrInstruction.setAutoAdd(false);
    }
}
