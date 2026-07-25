package pass;

import CLI.CompileSession;
import CLI.OptLevel;
import midend.llvm.frame.IrModule;
import pass.analysis.DominanceAnalysis;
import pass.transform.CfgNormalize;

import java.util.ArrayList;
import java.util.List;

public class PassManager {
    private static IrModule module;
    private static final List<Pass> passes = new ArrayList<>();

    private PassManager() {
    }

    public static void run(CompileSession session, IrModule irModule) {
        module = irModule;
        Pass.setSession(session);
        if (session.getOptions().level() != OptLevel.O1) {
            return;
        }
        passes.clear();
        buildPipeline();
        for (Pass pass : passes) {
            Result result = pass.run();
            session.getLog().log("[Pass] " + pass.getName()
                    + (result != null && result.isValid() ? " ok" : " skipped"));
        }
    }

    private static void register(Pass pass) {
        passes.add(pass);
    }

    private static void buildPipeline() {
        register(new CfgNormalize(module));
        register(new DominanceAnalysis(module));
    }
}